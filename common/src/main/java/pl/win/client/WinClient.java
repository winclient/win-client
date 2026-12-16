package pl.win.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import pl.win.client.compat.Compat;
import pl.win.client.core.Config;
import pl.win.client.core.I18n;
import pl.win.client.core.ModuleManager;
import pl.win.client.render.Toasts;

/** Punkt wejscia WIN Client (po stronie klienta). */
public class WinClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        I18n.init();
        ModuleManager.init();
        Config.load();

        Compat.registerHud((g, partial) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui || mc.player == null) return;
            ModuleManager.hud(g, partial);
            Toasts.render(g, g.guiWidth());
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ModuleManager.tick();
            Config.tick();
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide() && player == Minecraft.getInstance().player) ModuleManager.attack(entity);
            return InteractionResult.PASS;
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Config.save());
        System.out.println("[WIN Client] gotowy (" + Compat.VERSION_LABEL + ")");
    }
}
