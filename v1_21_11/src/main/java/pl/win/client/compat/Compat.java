package pl.win.client.compat;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import org.lwjgl.glfw.GLFW;
import java.util.List;

/**
 * Warstwa kompatybilnosci dla Minecraft 1.21.11 (ResourceLocation zmieniono na Identifier,
 * HUD rejestruje sie przez HudElementRegistry, okno ma handle()).
 */
public final class Compat {
    private Compat() {}

    public interface HudDraw {
        void draw(GuiGraphics g, float partialTick);
    }

    public static final String VERSION_LABEL = "1.21.11";

    public static void registerHud(HudDraw draw) {
        Identifier id = Identifier.fromNamespaceAndPath("win_client", "hud");
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id,
                (graphics, tracker) -> draw.draw(graphics, tracker.getGameTimeDeltaPartialTick(false)));
    }

    public static SoundEvent sound(String path) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(path));
    }

    public static void playUi(String path, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound(path), pitch, volume));
    }

    public static void playWorld(String path, double x, double y, double z, float volume, float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(x, y, z, sound(path), SoundSource.PLAYERS, volume, pitch, false);
    }

    public static boolean keyDown(int glfwKey) {
        long handle = Minecraft.getInstance().getWindow().handle();
        return GLFW.glfwGetKey(handle, glfwKey) == GLFW.GLFW_PRESS;
    }

    public static ParticleOptions dust(int rgb, float scale) {
        return new DustParticleOptions(rgb & 0xFFFFFF, scale);
    }

    public static void addEntity(ClientLevel level, Entity e) {
        level.addEntity(e);
    }

    public static void removeEntity(ClientLevel level, Entity e) {
        level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
    }

    /** Zaczyna transformacje 2D: przesuniecie + skala (para z {@link #pop}). */
    public static void push(GuiGraphics g, float tx, float ty, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(tx, ty);
        g.pose().scale(scale, scale);
    }

    /** Obrot wokol aktualnego poczatku ukladu (po {@link #push}), w radianach. */
    public static void rotate(GuiGraphics g, float rad) {
        g.pose().rotate(rad);
    }

    public static void pop(GuiGraphics g) {
        g.pose().popMatrix();
    }

    // ---- wlasne modele 3D (item_model) ----
    public static void setModel(ItemStack s, String name) {
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("win_client", name));
    }

    public static void resetModel(ItemStack s) {
        s.set(DataComponents.ITEM_MODEL, s.getItem().components().get(DataComponents.ITEM_MODEL));
    }

    public static void setTint(ItemStack s, int rgb) {
        s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(rgb & 0xFFFFFF)));
    }

    public static void clearTint(ItemStack s) {
        s.remove(DataComponents.CUSTOM_MODEL_DATA);
    }

    public static boolean hasTint(ItemStack s) {
        return s.get(DataComponents.CUSTOM_MODEL_DATA) != null;
    }

    public static boolean hasDefaultModel(ItemStack s) {
        Object d = s.getItem().components().get(DataComponents.ITEM_MODEL);
        return d != null && d.equals(s.get(DataComponents.ITEM_MODEL));
    }

    public static ItemStack modelStack(String name, int rgb, boolean tint) {
        ItemStack s = new ItemStack(Items.PAPER);
        setModel(s, name);
        if (tint) setTint(s, rgb);
        return s;
    }
}
