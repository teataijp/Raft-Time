package com.raftime.endlessocean.boss;

import com.raftime.endlessocean.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;

/**
 * The one Leviathan that is ours: the guardian of the End temple. Every other one, from Cataclysm's altar, an egg, a command or an old world, stays exactly as Cataclysm made it.
 * The mark is a named share of the size attribute, which the game saves with the creature and tells every client by itself.
 */
public final class Guardian {
    private Guardian() {}
    private static final ResourceLocation MARK = ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "guardian");

    private static EntityType<?> type; // asked for every creature drawn; without Cataclysm this is the pig, which never carries the mark
    /** Whether this is the guardian. Both sides. */
    public static boolean is(Entity e) { if (!(e instanceof Mob v) || v.getType() != (type == null ? type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(Encounter.LEVIATHAN) : type)) return false; AttributeInstance a = v.getAttribute(Attributes.SCALE); return a != null && a.hasModifier(MARK); }
    /** Marks it and gives it its size; also for one that was saved by an older version or with another size set. */
    static void mark(Mob b) {
        AttributeInstance a = b.getAttribute(Attributes.SCALE); if (a == null) return; double more = EOConfig.LEVIATHAN_SIZE.get() - 1; AttributeModifier m = a.getModifier(MARK); if (m != null && m.amount() == more && a.getBaseValue() == 1) return;
        a.setBaseValue(1); a.removeModifier(MARK); a.addPermanentModifier(new AttributeModifier(MARK, more, AttributeModifier.Operation.ADD_VALUE)); b.refreshDimensions();
    }
}
