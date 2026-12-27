package com.joedayz.training;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.smallrye.reactive.messaging.memory.TestingConnector;

import java.util.HashMap;
import java.util.Map;

public class KafkaTestResourceLifecycleManager implements QuarkusTestResourceLifecycleManager {
    @Override
    public Map<String, String> start() {
        Map<String, String> env = new HashMap<>();

        Map<String, String> props1 = TestingConnector.switchIncomingChannelsToTesting("new-speakers-in");
        Map<String, String> props2 = TestingConnector.switchOutgoingChannelsToTesting("new-speakers-out");
        Map<String, String> props3 = TestingConnector.switchOutgoingChannelsToTesting("employees-out");
        Map<String, String> props4 = TestingConnector.switchOutgoingChannelsToTesting("upstream-members-out");

        env.putAll(props1);
        env.putAll(props2);
        env.putAll(props3);
        env.putAll(props4);

        return env;
    }

    @Override
    public void stop() {
        TestingConnector.clear();
    }
}


