package com.joedayz.training;



import com.joedayz.training.event.BankAccountWasCreated;
import com.joedayz.training.event.HighRiskAccountWasDetected;
import com.joedayz.training.event.LowRiskAccountWasDetected;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.reactive.messaging.memory.TestOutgoing;
import io.smallrye.reactive.messaging.memory.TestIncoming;
import io.smallrye.reactive.messaging.memory.TestingConnector;
import org.eclipse.microprofile.reactive.messaging.spi.Connector;
import org.junit.jupiter.api.*;

import jakarta.inject.Inject;

@QuarkusTest
@QuarkusTestResource(KafkaTestResourceLifecycleManager.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FraudScoreNotificationTest {
    @Inject
    @Connector("smallrye-testing")
    TestingConnector connector;

    @Test
    @Order(1)
    void testNotificationForNoneRiskAlerts() {
        TestIncoming<BankAccountWasCreated> newAccountsIn = connector.incoming("new-bank-accounts-in");
        TestOutgoing<LowRiskAccountWasDetected> lowRiskAlertsOut = connector.outgoing("low-risk-alerts-out");
        TestOutgoing<HighRiskAccountWasDetected> highRiskAlertsOut = connector.outgoing("high-risk-alerts-out");

        BankAccountWasCreated triggerEvent = new BankAccountWasCreated(100L, 100L);
        newAccountsIn.deliver(triggerEvent);

        Assertions.assertEquals(0, lowRiskAlertsOut.sent().size());
        Assertions.assertEquals(0, highRiskAlertsOut.sent().size());
    }

    @Test
    @Order(2)
    void testNotificationForLowRiskAlerts() {
        TestIncoming<BankAccountWasCreated> newAccountsIn = connector.incoming("new-bank-accounts-in");
        TestOutgoing<LowRiskAccountWasDetected> lowRiskAlertsOut = connector.outgoing("low-risk-alerts-out");

        BankAccountWasCreated triggerEvent = new BankAccountWasCreated(200L, 5000L);
        newAccountsIn.deliver(triggerEvent);

        Assertions.assertEquals(1, lowRiskAlertsOut.sent().size());
    }

    @Test
    @Order(3)
    void testNotificationForHighRiskAlerts() {
        TestIncoming<BankAccountWasCreated> newAccountsIn = connector.incoming("new-bank-accounts-in");
        TestOutgoing<HighRiskAccountWasDetected> highRiskAlertsOut = connector.outgoing("high-risk-alerts-out");

        BankAccountWasCreated triggerEvent = new BankAccountWasCreated(200L, 200000L);
        newAccountsIn.deliver(triggerEvent);

        Assertions.assertEquals(1, highRiskAlertsOut.sent().size());
    }
}
