package com.joedayz.smartcity;

import java.util.List;
import java.util.concurrent.CompletionStage;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;
import com.joedayz.smartcity.weather.WeatherWarning;
import io.quarkus.logging.Log;

@jakarta.enterprise.context.ApplicationScoped
public class WeatherWarningsProcessor {

    @Inject
    ParkGuard guard;

    @Channel("parks-under-warning")
    Emitter<List<Park>> emitter;

    private final ObjectMapper objectMapper;

    public WeatherWarningsProcessor() {
        this.objectMapper = new JsonMapper();
    }

    @Incoming("weather-warnings")
    @Transactional
    public CompletionStage<Void> processWeatherWarning(Message<String> message) {
        try {
            String jsonString = message.getPayload();
            Log.info("[EVENT Received JSON] " + jsonString);
            
            WeatherWarning warning = objectMapper.readValue(jsonString, WeatherWarning.class);
            Log.info("[EVENT Received] " + warning);

            List<Park> parks = Park.find("city = ?1", warning.city).list();

            parks.forEach(park -> {
                guard.updateParkBasedOnWarning(park, warning);
            });

            return message.ack();
        } catch (Exception e) {
            Log.error("Error processing weather warning message: " + e.getMessage(), e);
            return message.nack(e);
        }
    }
}
