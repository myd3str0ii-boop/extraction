# Extraction Mode (Forge 1.20.1 + TACZ)

Mode de jeu « extraction » : lobby à Y=250 (ton `lobby.schem` embarqué), missions chronométrées avec quota d'argent
gagné en minant, extraction, banque, loadout TACZ.

## Compiler sur GitHub
1. Crée un dépôt et mets-y **le contenu de ce dossier** à la racine (`build.gradle` doit être à la racine, avec `.github/`).
2. Onglet **Actions** → workflow **Build** (lancé à chaque push, ou avec « Run workflow »).
3. Quand il est vert, télécharge l'archive **extractionmode-jar** en bas de la page du run.

En local (JDK 17) : `./gradlew build`, le jar est dans `build/libs/`.

## Dépendances en jeu
- TACZ pour Forge 1.20.1 (obligatoire).
- MrCrayfish's Furniture Mod: Refurbished (conseillé) : 38 blocs du lobby en viennent, sans lui ils sont remplacés par de l'air.

## Apparition près d'une grotte
La mission commence près d'une entrée de grotte. La recherche se fait pendant le compte à rebours et peut le prolonger.
Réglage : `requireCaveNearby` dans la config serveur.

## Commandes
- `/gamemode extraction` (ou `/extraction join`) : entre dans le mode, téléporte au lobby (construit au 1er usage).
- `/start extraction` : lance une mission (compte à rebours dans le chat, puis point d'apparition aléatoire).
- `/extraction` : s'extrait si le quota est atteint (compte à rebours 30 s).
- `/extraction abandon` : abandonne (équivaut à mourir). `/extraction leave` : quitte le mode (depuis le lobby).
- `/extraction lobby rebuild` (op) : reconstruit le lobby.
- Touche **TAB** (dans le lobby) : menu d'équipement.

## Fichiers à modifier
- `config/extractionmode-client.toml` : position du timer et de la jauge d'argent (ancrage + décalage).
- `world/serverconfig/extractionmode-server.toml` : quotas, durées, valeurs des minerais, kit de départ, coordonnées du lobby…
- `Catalog.java` : prix des armes et des accessoires.
