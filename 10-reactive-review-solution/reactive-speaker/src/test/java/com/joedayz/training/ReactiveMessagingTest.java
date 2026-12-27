package com.joedayz.training;


import com.joedayz.training.event.EmployeeSignedUp;
import com.joedayz.training.event.SpeakerWasCreated;
import com.joedayz.training.event.UpstreamMemberSignedUp;
import com.joedayz.training.model.Affiliation;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.reactive.messaging.memory.TestOutgoing;
import io.smallrye.reactive.messaging.memory.TestIncoming;
import io.smallrye.reactive.messaging.memory.TestingConnector;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.eclipse.microprofile.reactive.messaging.spi.Connector;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import jakarta.inject.Inject;
import java.util.List;

import static com.joedayz.training.SpeakerResourceTest.*;
import static org.awaitility.Awaitility.await;

@QuarkusTest
@QuarkusTestResource(KafkaTestResourceLifecycleManager.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ReactiveMessagingTest {
    @Inject
    @Connector("smallrye-testing")
    TestingConnector connector;

    @Test
    public void givenANewRedHatSpeakerAnEventIsFired() {
        TestIncoming<SpeakerWasCreated> eventsIn = connector.incoming("new-speakers-in");
        TestOutgoing<EmployeeSignedUp> eventsOut = connector.outgoing("employees-out");

        SpeakerWasCreated initialEvent = new SpeakerWasCreated(
                TESTING_ID,
                TESTING_NAME,
                Affiliation.RED_HAT,
                TESTING_EMAIL
        );

        eventsIn.deliver(initialEvent);

        await().<List<? extends Message<EmployeeSignedUp>>>until(eventsOut::sent, t -> t.size() == 1);

        EmployeeSignedUp queuedEvent = eventsOut.sent().get(0).getPayload();

        Assertions.assertEquals(TESTING_ID, queuedEvent.speakerId);
        Assertions.assertEquals(TESTING_NAME, queuedEvent.fullName);
        Assertions.assertEquals(TESTING_EMAIL, queuedEvent.email);
    }

    @Test
    public void givenAnUpstreamSpeakerAnEventIsFired() {
        TestIncoming<SpeakerWasCreated> eventsIn = connector.incoming("new-speakers-in");
        TestOutgoing<UpstreamMemberSignedUp> eventsOut = connector.outgoing("upstream-members-out");

        SpeakerWasCreated initialEvent = new SpeakerWasCreated(
                TESTING_ID,
                TESTING_NAME,
                Affiliation.GNOME_FOUNDATION,
                TESTING_EMAIL
        );

        eventsIn.deliver(initialEvent);

        await().<List<? extends Message<UpstreamMemberSignedUp>>>until(eventsOut::sent, t -> t.size() == 1);

        UpstreamMemberSignedUp queuedEvent = eventsOut.sent().get(0).getPayload();

        Assertions.assertEquals(TESTING_ID, queuedEvent.speakerId);
        Assertions.assertEquals(TESTING_NAME, queuedEvent.fullName);
        Assertions.assertEquals(TESTING_EMAIL, queuedEvent.email);
    }
}
