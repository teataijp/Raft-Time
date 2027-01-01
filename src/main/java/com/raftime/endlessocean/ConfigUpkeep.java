package com.raftime.endlessocean;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.*;

/**
 * A config file keeps the values it was written with, so a new default never reaches anybody who played an older version. Here stands which defaults have changed: a value that is
 * still exactly the old default gets the new one, once; everything else was chosen by somebody and stays. The same number chosen on purpose cannot be told apart from it.
 * The file is config/endlessocean-common.toml, one for all worlds of an installation. The game does not send it to others: on a server the server's own file counts.
 */
final class ConfigUpkeep {
    private ConfigUpkeep() {}
    /** From this version on the key has another default than the one named here. To change one more, raise NOW and add a line. */
    private record Changed(int version, ModConfigSpec.ConfigValue<?> key, Object was) {}
    static final int NOW = 3;
    private static final List<Changed> CHANGED = List.of(new Changed(2, EOConfig.SPEED_CALM, 25), new Changed(3, EOConfig.SERPENTS, 0.5), new Changed(3, EOConfig.ANCHOR_DROP, 30), new Changed(3, EOConfig.ANCHOR_RAISE, 100));

    static void loaded(ModConfigEvent.Loading e) {
        if (e.getConfig().getSpec() != EOConfig.COMMON || EOConfig.CONFIG_VERSION.get() >= NOW) return;
        int from = EOConfig.CONFIG_VERSION.get(); for (Changed c : CHANGED) if (c.version > from && c.was.equals(c.key.get())) renew(c.key);
        EOConfig.CONFIG_VERSION.set(NOW); EOConfig.COMMON.save();
    }
    private static <T> void renew(ModConfigSpec.ConfigValue<T> key) { T old = key.get(), now = key.getDefault(); if (old.equals(now)) return; key.set(now); org.slf4j.LoggerFactory.getLogger("Endless Ocean").info("Config: {} was still the old default {}, now {}", String.join(".", key.getPath()), old, now); }
}
