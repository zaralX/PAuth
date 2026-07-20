package ru.zaralx.pauth;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    public enum PremiumMode {
        /** Names owned by Mojang accounts can only be used by their licensed owners. */
        STRICT,
        /** Unknown names never trigger a Mojang lookup; anyone may register any free name. */
        LENIENT
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<PremiumMode> PREMIUM_MODE = BUILDER
            .comment("STRICT: if a username belongs to a Mojang account, only the licensed owner can join with it (others are kicked).",
                    "LENIENT: unknown names are never checked against Mojang; first join can register with any free name.")
            .defineEnum("premiumMode", PremiumMode.STRICT);

    public static final ModConfigSpec.BooleanValue OFFLINE_UUID_FOR_PREMIUM = BUILDER
            .comment("If true, premium players get the same offline-style UUID as cracked players (stable player data,",
                    "but breaks skins). If false, premium players keep their real Mojang UUID.")
            .define("offlineUuidForPremium", false);

    public static final ModConfigSpec.IntValue LOGIN_TIMEOUT_SECONDS = BUILDER
            .comment("Seconds an unauthenticated player may stay on the server before being kicked.")
            .defineInRange("loginTimeoutSeconds", 60, 10, 600);

    public static final ModConfigSpec.IntValue SESSION_MINUTES = BUILDER
            .comment("If a registered player rejoins from the same IP within this many minutes, /login is skipped. 0 disables sessions.")
            .defineInRange("sessionMinutes", 30, 0, 10080);

    public static final ModConfigSpec.IntValue MAX_LOGIN_ATTEMPTS = BUILDER
            .comment("Wrong password attempts before the player is kicked.")
            .defineInRange("maxLoginAttempts", 3, 1, 10);

    public static final ModConfigSpec.IntValue MOJANG_API_TIMEOUT_MS = BUILDER
            .comment("Timeout for Mojang API requests.")
            .defineInRange("mojangApiTimeoutMs", 5000, 500, 30000);

    public static final ModConfigSpec.BooleanValue KICK_ON_API_ERROR = BUILDER
            .comment("STRICT mode only: when the Mojang API is unreachable and a name is unknown, the mod cannot tell",
                    "whether it belongs to a licensed account. If true (secure), such a login is refused with 'try again later'",
                    "so nobody can squat a premium name during an outage. If false, the player falls through to offline",
                    "registration (convenient, but a premium name could be hijacked while the API is down).")
            .define("kickOnApiError", true);

    public static final ModConfigSpec.IntValue MIN_PASSWORD_LENGTH = BUILDER
            .defineInRange("minPasswordLength", 4, 1, 32);

    public static final ModConfigSpec.BooleanValue APPLY_BLINDNESS = BUILDER
            .comment("Apply blindness to players while they are not logged in.")
            .define("applyBlindness", true);
    public static final ModConfigSpec.ConfigValue<String> LANGUAGE = BUILDER
            .comment("Language for player-facing messages: \"ru\" or \"en\".")
            .defineInList("language", "ru", java.util.List.of("ru", "en"));



    public static final ModConfigSpec SPEC = BUILDER.build();
}
