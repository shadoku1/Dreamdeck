package com.bubline.dexhub;

class MenuEntry {
        final String id;
        final String label;
        final String pillOn;
        final String pillOff;
        final boolean active;

        MenuEntry(String id, String label, boolean active, String pillOn, String pillOff) {
            this.id = id;
            this.label = label;
            this.active = active;
            this.pillOn = pillOn;
            this.pillOff = pillOff;
        }
    }
