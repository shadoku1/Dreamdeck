package com.bubline.dexhub;

class AppEntry {
        final String pkg;
        final String title;
        final String tag;
        final int tagColor;
        final int curatedOrder;
        final boolean isGame;
        final String romPath;
        final String emulatorPkg;
        ArtworkScraper.MediaPaths media;

        AppEntry(String pkg, String title, String tag, int tagColor, int curatedOrder,
                 boolean isGame, ArtworkScraper.MediaPaths media) {
            this(pkg, title, tag, tagColor, curatedOrder, isGame, null, null, media);
        }

        AppEntry(String pkg, String title, String tag, int tagColor, int curatedOrder,
                 boolean isGame, String romPath, String emulatorPkg, ArtworkScraper.MediaPaths media) {
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.tagColor = tagColor;
            this.curatedOrder = curatedOrder;
            this.isGame = isGame;
            this.romPath = romPath;
            this.emulatorPkg = emulatorPkg;
            this.media = media;
        }
    }
