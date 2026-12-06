package dev.asyncluna.zenith.memberoftheweek;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRound;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

class MemberOfTheWeekMessageFactoryTest {
    private static final String VOTING_ROLE_ID = "1526317499862356018";
    private static final Locale LOCALE = Locale.ENGLISH;

    @Test
    void mentionsVotingNotificationRoleAndAllowsThatRoleMention() {
        var message = createFactory().createVotingMessage(round(), LOCALE, VOTING_ROLE_ID);
        String request = message.asRequest().getJsonPayload().toString();

        assertThat(request).contains("<@&" + VOTING_ROLE_ID + ">");
        assertThat(request.split(VOTING_ROLE_ID, -1)).hasSize(3);
    }

    @Test
    void omitsVotingRoleMentionWhenNotificationRoleIsUnset() {
        var message = createFactory().createVotingMessage(round(), LOCALE, null);
        String request = message.asRequest().getJsonPayload().toString();

        assertThat(request).doesNotContain("<@&");
        assertThat(request).doesNotContain(VOTING_ROLE_ID);
    }

    private MemberOfTheWeekMessageFactory createFactory() {
        var messageSource = mock(MessageSource.class);
        when(messageSource.getMessage(anyString(), isNull(), any(Locale.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        return new MemberOfTheWeekMessageFactory(new I18nManager(messageSource), Clock.systemUTC());
    }

    private MemberOfTheWeekRound round() {
        return MemberOfTheWeekRound.builder().id("round").endsAt(Instant.EPOCH).build();
    }
}
