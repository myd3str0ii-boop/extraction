package fr.extractionmode.game;

import com.mojang.brigadier.ParseResults;
import fr.extractionmode.ExtractionMod;
import fr.extractionmode.config.ServerConfig;
import fr.extractionmode.data.Catalog;
import fr.extractionmode.data.ExtractionData;
import fr.extractionmode.data.Names;
import fr.extractionmode.data.PlayerProfile;
import fr.extractionmode.data.PlayerProfile.State;
import fr.extractionmode.network.ActionPacket;
import fr.extractionmode.network.Net;
import fr.extractionmode.network.SyncPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Machine à états du mode extraction + gestion des évènements Forge. */
@Mod.EventBusSubscriber(modid = ExtractionMod.MODID)
public final class ExtractionManager {
    private static final Set<UUID> DEAD_IN_RUN = new HashSet<>();
    private static final Map<UUID, Set<Long>> PLACED_ORES = new HashMap<>();
    private static final Map<UUID, CaveFinder> SEARCHES = new HashMap<>();

    private ExtractionManager() { }

    // ------------------------------------------------------------------ utilitaires

    private static PlayerProfile lookup(ServerPlayer p) {
        return ExtractionData.get(p.server).profiles.get(p.getUUID());
    }

    private static PlayerProfile profile(ServerPlayer p) {
        return ExtractionData.get(p.server).profile(p.getUUID());
    }

    private static void dirty(ServerPlayer p) {
        ExtractionData.get(p.server).setDirty();
    }

    private static void msg(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("msg.extractionmode." + key, args));
    }

    private static void bar(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("msg.extractionmode." + key, args), true);
    }

    public static void sync(ServerPlayer p) {
        PlayerProfile pr = lookup(p);
        if (pr != null) Net.sendTo(p, new SyncPacket(pr.save()));
    }

    private static String fmt(int ticks) {
        int s = Math.max(0, ticks / 20);
        return String.format("%d:%02d", s / 60, s % 60);
    }

    // ------------------------------------------------------------------ mode

    public static void enterMode(ServerPlayer p) {
        PlayerProfile pr = profile(p);
        if (pr.inMode) {
            msg(p, "already");
            return;
        }
        pr.inMode = true;
        pr.state = State.LOBBY;
        pr.earned = 0;
        pr.hasReturn = true;
        pr.retDim = p.level().dimension().location().toString();
        pr.retX = p.getX();
        pr.retY = p.getY();
        pr.retZ = p.getZ();
        pr.retYaw = p.getYRot();
        pr.prevMode = p.gameMode.getGameModeForPlayer().getId();
        dirty(p);
        msg(p, "entering");
        sendToLobbyWhenReady(p);
    }

    /** Téléporte au lobby, en le construisant d'abord s'il n'existe pas encore. */
    private static void sendToLobbyWhenReady(ServerPlayer p) {
        if (!LobbyBuilder.isBuilding() && ExtractionData.get(p.server).lobbyBuilt) {
            toLobby(p);
            return;
        }
        msg(p, "lobby_building");
        UUID id = p.getUUID();
        LobbyBuilder.ensureBuilt(p.server, () -> {
            ServerPlayer again = p.server.getPlayerList().getPlayer(id);
            if (again == null) return;
            PlayerProfile now = lookup(again);
            if (now != null && now.inMode && now.state == State.LOBBY) toLobby(again);
        });
    }

    public static void leaveMode(ServerPlayer p) {
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) {
            msg(p, "not_in_mode");
            return;
        }
        if (pr.state != State.LOBBY) {
            msg(p, "cant_leave");
            return;
        }
        LoadoutService.removePrimary(p);
        pr.inMode = false;
        if (pr.hasReturn) {
            ServerLevel lvl = p.server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(pr.retDim)));
            if (lvl == null) lvl = p.server.overworld();
            p.teleportTo(lvl, pr.retX, pr.retY, pr.retZ, pr.retYaw, 0f);
        }
        p.setGameMode(GameType.byId(pr.prevMode));
        dirty(p);
        msg(p, "left");
        sync(p);
    }

    public static void rebuildLobby(MinecraftServer server) {
        LobbyBuilder.rebuild(server);
    }

    private static void toLobby(ServerPlayer p) {
        PlayerProfile pr = profile(p);
        ServerLevel lvl = p.server.overworld();
        p.teleportTo(lvl, ServerConfig.LOBBY_X.get() + 0.5, ServerConfig.LOBBY_Y.get(), ServerConfig.LOBBY_Z.get() + 0.5, 0f, 0f);
        p.setGameMode(GameType.ADVENTURE);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(20f);
        p.clearFire();
        p.fallDistance = 0;
        LoadoutService.refreshPrimary(p, pr);
        sync(p);
    }

    // ------------------------------------------------------------------ mission

    public static void startRun(ServerPlayer p) {
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) {
            msg(p, "not_in_mode");
            return;
        }
        if (pr.state != State.LOBBY) {
            msg(p, "already_running");
            return;
        }
        if (LobbyBuilder.isBuilding() || !ExtractionData.get(p.server).lobbyBuilt) {
            sendToLobbyWhenReady(p);
            return;
        }
        int minQ = ServerConfig.MIN_QUOTA.get(), maxQ = Math.max(minQ, ServerConfig.MAX_QUOTA.get());
        int quota = minQ + p.getRandom().nextInt(maxQ - minQ + 1);
        quota = Math.max(minQ, Math.min(maxQ, Math.round(quota / 5f) * 5));
        double f = maxQ == minQ ? 0 : (double) (quota - minQ) / (maxQ - minQ);
        double minutes = ServerConfig.MIN_MINUTES.get() + f * (ServerConfig.MAX_MINUTES.get() - ServerConfig.MIN_MINUTES.get());
        pr.quota = quota;
        pr.totalTicks = (int) Math.round(minutes * 60 * 20);
        pr.ticksLeft = pr.totalTicks;
        pr.earned = 0;
        pr.state = State.STARTING;
        SEARCHES.remove(p.getUUID());
        pr.countdown = ServerConfig.START_COUNTDOWN.get() * 20;
        msg(p, "start_info", quota, fmt(pr.totalTicks));
        dirty(p);
        sync(p);
    }

    private static void dropIntoWorld(ServerPlayer p, PlayerProfile pr) {
        ServerLevel lvl = p.server.overworld();
        CaveFinder search = SEARCHES.remove(p.getUUID());
        CaveFinder.Result cave = search == null ? null : search.result();
        BlockPos pos = cave != null ? cave.spawn()
                : SpawnFinder.find(lvl, p.getRandom(), ServerConfig.SPAWN_MIN.get(), ServerConfig.SPAWN_MAX.get());
        float yaw = p.getYRot();
        if (cave != null) { // le joueur regarde vers la grotte
            yaw = (float) Math.toDegrees(Math.atan2(cave.entrance().getZ() - pos.getZ(), cave.entrance().getX() - pos.getX())) - 90f;
        }
        p.teleportTo(lvl, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(10f);
        p.fallDistance = 0;
        pr.state = State.RUNNING;
        pr.earned = 0;
        pr.ticksLeft = pr.totalTicks;
        PLACED_ORES.remove(p.getUUID());
        LoadoutService.refreshPrimary(p, pr);
        LoadoutService.giveStartAmmo(p, pr);
        LoadoutService.giveKit(p);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4)); // 5 s de protection
        msg(p, "dropped", pr.quota, fmt(pr.totalTicks));
        if (cave != null) {
            int distance = (int) Math.round(Math.sqrt(pos.distSqr(cave.entrance())));
            msg(p, "cave_hint", distance, cave.entrance().getY());
        }
        dirty(p);
        sync(p);
    }

    private static void expire(ServerPlayer p, PlayerProfile pr) {
        pr.state = State.EXPIRED;
        pr.ticksLeft = 0;
        msg(p, "expired");
        applyPoison(p);
        dirty(p);
        sync(p);
    }

    private static void applyPoison(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.POISON, -1 /* durée infinie */, 0, false, true, true));
    }

    public static void requestExtraction(ServerPlayer p) {
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) {
            msg(p, "not_in_mode");
            return;
        }
        switch (pr.state) {
            case RUNNING -> {
                if (pr.earned < pr.quota) {
                    msg(p, "extract_early", pr.quota - pr.earned);
                    return;
                }
                pr.state = State.EXTRACTING;
                pr.countdown = ServerConfig.EXTRACT_COUNTDOWN.get() * 20;
                msg(p, "extract_start", ServerConfig.EXTRACT_COUNTDOWN.get());
                dirty(p);
                sync(p);
            }
            case EXTRACTING -> msg(p, "extract_already", pr.countdown / 20);
            case EXPIRED -> msg(p, "extract_expired");
            default -> msg(p, "extract_none");
        }
    }

    private static void completeExtraction(ServerPlayer p, PlayerProfile pr) {
        int profit = Math.max(0, pr.earned - pr.quota);
        pr.bank += profit;
        pr.state = State.LOBBY;
        pr.earned = 0;
        pr.quota = 0;
        toLobby(p);
        msg(p, "extract_done", profit, pr.bank);
        dirty(p);
        sync(p);
    }

    public static void abandon(ServerPlayer p) {
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) {
            msg(p, "not_in_mode");
            return;
        }
        if (pr.state == State.STARTING) {
            pr.state = State.LOBBY;
            SEARCHES.remove(p.getUUID());
            msg(p, "cancelled");
            dirty(p);
            sync(p);
        } else if (pr.inRun()) {
            p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
        } else {
            msg(p, "abandon_none");
        }
    }

    // ------------------------------------------------------------------ menu d'équipement

    public static void handleAction(ServerPlayer p, int action, String arg) {
        if (p == null) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode || pr.state != State.LOBBY) {
            msg(p, "need_lobby");
            return;
        }
        switch (action) {
            case ActionPacket.SELECT_PRIMARY -> {
                Catalog.Gun g = Catalog.gun(arg);
                if (g == null) return;
                pr.primary = g.id();
                LoadoutService.refreshPrimary(p, pr);
                msg(p, "primary_set", Names.pretty(g.id()));
            }
            case ActionPacket.BUY_ATTACHMENT -> {
                Catalog.Att a = Catalog.att(arg);
                if (a == null) return;
                if (pr.bank < a.price()) {
                    msg(p, "not_enough");
                    return;
                }
                ItemStack plain = TaczCompat.buildGun(LoadoutService.primaryGun(pr).id(), Map.of(), 1);
                if (!TaczCompat.allowAttachment(plain, a.id())) {
                    msg(p, "incompatible");
                    return;
                }
                pr.bank -= a.price();
                pr.equipment.put(a.type(), new PlayerProfile.Equip(a.id(), ServerConfig.EQUIP_LIVES.get()));
                LoadoutService.refreshPrimary(p, pr);
                msg(p, "bought", Names.pretty(a.id()), a.price());
            }
            case ActionPacket.BUY_SECONDARY -> {
                Catalog.Gun g = Catalog.gun(arg);
                if (g == null) return;
                if (pr.bank < g.price()) {
                    msg(p, "not_enough");
                    return;
                }
                ItemStack gun = TaczCompat.buildGun(g.id(), Map.of(), g.mag());
                if (gun.isEmpty()) {
                    msg(p, "no_gun");
                    return;
                }
                pr.bank -= g.price();
                LoadoutService.give(p, gun);
                LoadoutService.give(p, TaczCompat.buildAmmo(g.ammo(), g.mag() * 2));
                msg(p, "bought", Names.pretty(g.id()), g.price());
            }
            default -> { return; }
        }
        dirty(p);
        sync(p);
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        LobbyBuilder.tick(server);
        ExtractionData d = ExtractionData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerProfile pr = d.profiles.get(p.getUUID());
            if (pr != null && pr.inMode) tickPlayer(p, pr, d);
        }
    }

    private static void lobbyUpkeep(ServerPlayer p) {
        if (p.gameMode.getGameModeForPlayer() != GameType.ADVENTURE) p.setGameMode(GameType.ADVENTURE);
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(20f);
        if (p.getHealth() < p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        p.clearFire();
        // sécurité anti-vide (pas pendant la construction : le sol n'existe pas encore)
        if (p.getY() < ServerConfig.LOBBY_Y.get() - 80
                && !LobbyBuilder.isBuilding() && ExtractionData.get(p.server).lobbyBuilt) toLobby(p);
    }

    private static void tickStarting(ServerPlayer p, PlayerProfile pr, boolean sec) {
        CaveFinder search = null;
        if (ServerConfig.REQUIRE_CAVE.get()) {
            search = SEARCHES.computeIfAbsent(p.getUUID(), k -> new CaveFinder(p.server.overworld(),
                    ServerConfig.SPAWN_MIN.get(), ServerConfig.SPAWN_MAX.get()));
            if (p.tickCount % 4 == 0) search.step(); // un chunk à la fois, pendant le compte à rebours
        }
        if (pr.countdown > 0) pr.countdown--;
        if (pr.countdown > 0) {
            int s = pr.countdown / 20;
            if (pr.countdown % 20 == 0 && (s <= 5 || s % 5 == 0)) {
                msg(p, "countdown", s);
                sync(p);
            }
        } else if (search == null || search.result() != null) {
            dropIntoWorld(p, pr);
        } else if (search.exhausted()) {
            SEARCHES.remove(p.getUUID());
            pr.state = State.LOBBY;
            msg(p, "no_cave");
            dirty(p);
            sync(p);
        } else if (sec) {
            bar(p, "searching_cave");
        }
    }

    private static void tickPlayer(ServerPlayer p, PlayerProfile pr, ExtractionData d) {
        // Joueur mort : ne rien toucher (surtout pas sa vie) tant qu'il n'a pas cliqué sur Réapparaître.
        if (!p.isAlive()) return;
        boolean sec = p.tickCount % 20 == 0;
        switch (pr.state) {
            case LOBBY -> {
                if (sec) lobbyUpkeep(p);
            }
            case STARTING -> {
                if (sec) lobbyUpkeep(p);
                tickStarting(p, pr, sec);
            }
            case RUNNING -> {
                pr.ticksLeft--;
                if (pr.ticksLeft <= 0) {
                    expire(p, pr);
                } else if (pr.ticksLeft % 20 == 0) {
                    int s = pr.ticksLeft / 20;
                    if (s == 300 || s == 60 || s == 30 || s == 10) msg(p, "time_warning", fmt(pr.ticksLeft));
                    sync(p);
                    d.setDirty();
                }
            }
            case EXPIRED -> {
                if (p.getHealth() > 1.0F) p.setHealth(1.0F); // reste à un demi-cœur
                if (sec && !p.hasEffect(MobEffects.POISON)) applyPoison(p);
            }
            case EXTRACTING -> {
                pr.countdown--;
                if (pr.countdown <= 0) {
                    completeExtraction(p, pr);
                } else if (pr.countdown % 20 == 0) {
                    int s = pr.countdown / 20;
                    if (s <= 5 || s % 10 == 0) msg(p, "extract_count", s);
                    sync(p);
                    d.setDirty();
                }
            }
        }
    }

    // ------------------------------------------------------------------ argent (minerais)

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode || (pr.state != State.RUNNING && pr.state != State.EXTRACTING)) return;
        if (p.isCreative() || !p.hasCorrectToolForDrops(e.getState())) return;
        int value = OreValues.value(e.getState());
        if (value <= 0) return;
        Set<Long> placed = PLACED_ORES.get(p.getUUID());
        if (placed != null && placed.remove(e.getPos().asLong())) return; // minerai posé par le joueur : 0$
        int before = pr.earned;
        pr.earned += value;
        bar(p, "earned", value, pr.earned, pr.quota);
        if (before < pr.quota && pr.earned >= pr.quota && pr.state == State.RUNNING) msg(p, "quota_reached");
        dirty(p);
        sync(p);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode || !pr.inRun()) return;
        if (OreValues.value(e.getPlacedBlock()) > 0)
            PLACED_ORES.computeIfAbsent(p.getUUID(), k -> new HashSet<>()).add(e.getPos().asLong());
    }

    // ------------------------------------------------------------------ mort / respawn

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode || pr.state == State.LOBBY) return;
        if (pr.state == State.STARTING) {
            pr.state = State.LOBBY;
            SEARCHES.remove(p.getUUID());
            return;
        }
        // Mission échouée : argent perdu, inventaire perdu (l'arme principale est redonnée au respawn)
        DEAD_IN_RUN.add(p.getUUID());
        pr.state = State.LOBBY;
        pr.earned = 0;
        pr.quota = 0;
        Iterator<Map.Entry<String, PlayerProfile.Equip>> it = pr.equipment.entrySet().iterator();
        while (it.hasNext()) {
            PlayerProfile.Equip eq = it.next().getValue();
            if (--eq.lives <= 0) {
                it.remove();
                msg(p, "equip_expired", Names.pretty(eq.id), ServerConfig.EQUIP_LIVES.get());
            }
        }
        p.getInventory().clearContent();
        msg(p, "failed");
        PLACED_ORES.remove(p.getUUID());
        dirty(p);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && DEAD_IN_RUN.contains(p.getUUID())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onXpDrop(LivingExperienceDropEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && DEAD_IN_RUN.contains(p.getUUID())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isEndConquered()) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) return;
        DEAD_IN_RUN.remove(p.getUUID());
        pr.state = State.LOBBY;
        toLobby(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) return;
        if (pr.state == State.LOBBY && !ExtractionData.get(p.server).lobbyBuilt) {
            sendToLobbyWhenReady(p); // construction interrompue par la fermeture du monde
            sync(p);
            return;
        }
        if (DEAD_IN_RUN.remove(p.getUUID()) || (pr.state == State.LOBBY && p.getY() < ServerConfig.LOBBY_Y.get() - 60)) {
            toLobby(p);
        } else {
            sync(p);
        }
    }

    /** L'arme principale ne peut pas être jetée (évite de la dupliquer via le menu). */
    @SubscribeEvent
    public static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getEntity().getItem();
        if (!stack.hasTag() || !stack.getTag().getBoolean(LoadoutService.PRIMARY_TAG)) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode) return;
        if (p.getInventory().add(stack.copy())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent e) {
        DEAD_IN_RUN.clear();
        PLACED_ORES.clear();
        SEARCHES.clear();
        LobbyBuilder.reset();
    }

    /** Pas de dégâts dans le lobby (sauf /kill et le vide). */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode || (pr.state != State.LOBBY && pr.state != State.STARTING)) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------ /gamemode extraction

    @SubscribeEvent
    public static void onCommand(CommandEvent e) {
        ParseResults<CommandSourceStack> parse = e.getParseResults();
        String cmd = parse.getReader().getString().trim();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        String[] a = cmd.split("\\s+");
        if (a.length < 2 || !(a[0].equals("gamemode") || a[0].equals("minecraft:gamemode"))) return;
        CommandSourceStack src = parse.getContext().getSource();
        ServerPlayer p = src.getPlayer();
        if (p == null) return;
        boolean self = a.length == 2 || a[2].equals("@s") || a[2].equalsIgnoreCase(p.getGameProfile().getName());
        if (!self) return;
        String mode = a[1].toLowerCase();
        if (mode.equals("extraction")) {
            e.setCanceled(true);
            enterMode(p);
            return;
        }
        if (!(mode.equals("survival") || mode.equals("creative") || mode.equals("adventure") || mode.equals("spectator"))) return;
        PlayerProfile pr = lookup(p);
        if (pr == null || !pr.inMode || !src.hasPermission(2)) return;
        if (pr.state == State.LOBBY) {
            leaveMode(p); // la commande vanilla applique ensuite le mode demandé
        } else {
            e.setCanceled(true);
            msg(p, "cant_leave");
        }
    }
}
