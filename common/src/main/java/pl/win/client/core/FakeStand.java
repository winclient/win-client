package pl.win.client.core;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pl.win.client.compat.Compat;

/** Niewidzialny, tylko-kliencki stojak z wlasnym modelem 3D na glowie. Nie da sie go trafic ani zepchnac. */
public class FakeStand extends ArmorStand {
    private static int counter;
    public final ItemStack head;
    private boolean first = true;

    public FakeStand(Level level, ItemStack head) {
        super(EntityType.ARMOR_STAND, level);
        this.head = head;
        setItemSlot(EquipmentSlot.HEAD, head);
        setInvisible(true);
        setNoGravity(true);
        setSilent(true);
        this.noPhysics = true;
        setId(Integer.MIN_VALUE / 2 + 600000 + (counter++ % 100000));
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    public void setScaleValue(double s) {
        try {
            var a = getAttribute(Attributes.SCALE);
            if (a != null) a.setBaseValue(s);
        } catch (Throwable ignored) {}
    }

    /** Ustawia pozycje (y = stopy stojaka) i obrot, z zachowaniem plynnej interpolacji. */
    public void place(double x, double y, double z, float yaw) {
        if (first) {
            this.xo = this.xOld = x;
            this.yo = this.yOld = y;
            this.zo = this.zOld = z;
            this.yRotO = this.yBodyRotO = this.yHeadRotO = yaw;
            first = false;
        } else {
            this.xo = this.xOld = getX();
            this.yo = this.yOld = getY();
            this.zo = this.zOld = getZ();
            this.yRotO = getYRot();
            this.yBodyRotO = this.yBodyRot;
            this.yHeadRotO = this.yHeadRot;
        }
        setPos(x, y, z);
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    public void addTo(ClientLevel level) {
        Compat.addEntity(level, this);
    }

    public void removeFrom(ClientLevel level) {
        try { Compat.removeEntity(level, this); } catch (Throwable ignored) {}
    }
}
