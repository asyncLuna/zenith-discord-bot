package dev.asyncluna.zenith.memberoftheweek.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zenith.member-of-the-week")
public record MemberOfTheWeekProperties(String timezone, String cron, Duration votingDuration) {}
