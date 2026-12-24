package com.revibe.backend.application.service.discovery;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.output.discovery.DismissalPort;
import com.revibe.backend.application.ports.output.discovery.DismissalPort.Target;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DismissSuggestionServiceTest {

    private final UUID me = UUID.randomUUID();
    private final UUID target = UUID.randomUUID();

    @Mock
    private DismissalPort dismissals;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private GetEventUseCase getEvent;
    @InjectMocks
    private DismissSuggestionService service;

    @Test
    void dismissesAndRestores() {
        when(userQuery.findActive(target))
                .thenReturn(Optional.of(new PublicUser(target, "ana", "Ana", null, null, null, false)));

        service.dismissUser(me, target);
        service.restoreUser(me, target);
        service.dismissEvent(me, target);
        service.restoreEvent(me, target);

        verify(dismissals).add(me, Target.USER, target);
        verify(dismissals).remove(me, Target.USER, target);
        verify(dismissals).add(me, Target.EVENT, target);
        verify(dismissals).remove(me, Target.EVENT, target);
    }

    @Test
    void onlyWhatYouCanSee() {
        when(userQuery.findActive(target)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.dismissUser(me, target)).isInstanceOf(UserNotFoundException.class);

        when(userQuery.findActive(target))
                .thenReturn(Optional.of(new PublicUser(target, "ana", "Ana", null, null, null, false)));
        when(socialGraph.isBlockedEitherWay(me, target)).thenReturn(true);
        assertThatThrownBy(() -> service.dismissUser(me, target)).isInstanceOf(UserNotFoundException.class);

        when(getEvent.get(new GetEventQuery(target, me))).thenThrow(new EventNotFoundException());
        assertThatThrownBy(() -> service.dismissEvent(me, target)).isInstanceOf(EventNotFoundException.class);
        verifyNoInteractions(dismissals);
    }
}
