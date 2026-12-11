package dev.asyncluna.zenith.discord.feature.overwatch.herodata;

import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiQueryParam;

public record HeroDataSession(String userId, String heroKey, OverfastApiQueryParam.Locale locale) {}
