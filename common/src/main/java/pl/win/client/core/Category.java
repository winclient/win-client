package pl.win.client.core;

public enum Category {
    AMBIENCE("ambience"),
    WORLD("world"),
    ENTITIES("entities"),
    HUD("hud"),
    CAMERA("camera"),
    CLIENT("client");

    public final String id;

    Category(String id) {
        this.id = id;
    }

    public String title() {
        return I18n.tr("cat." + id);
    }
}
