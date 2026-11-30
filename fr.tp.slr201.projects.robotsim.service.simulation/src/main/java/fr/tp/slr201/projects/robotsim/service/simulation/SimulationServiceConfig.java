package fr.tp.slr201.projects.robotsim.service.simulation;

import java.util.HashMap;
import java.util.Map;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.robotsim.json.FactoryModelObjectMapper;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.net.RemoteFactoryPersistenceManager;
import fr.tp.inf112.projects.robotsim.net.SimulationServiceUtils;

/**
 * Supplies the beans the simulation service needs.
 */
@Configuration
public class SimulationServiceConfig {

	/**
	 * Spring would otherwise serialize the factory models with a plain mapper,
	 * which does not write the concrete class of the components and therefore
	 * produces text the simulator cannot parse back. This replaces it with the
	 * very mapper the simulator uses.
	 */
	@Bean
	@Primary
	public ObjectMapper objectMapper() {
		return FactoryModelObjectMapper.newObjectMapper();
	}

	/**
	 * Reads the factory models from the persistence server of the previous
	 * exercise. No model chooser is needed, as the service never asks a user
	 * which model to open: the simulator passes the identifier.
	 */
	@Bean
	public RemoteFactoryPersistenceManager persistenceManager(
			@Value("${robotsim.persistence.host}") final String host,
			@Value("${robotsim.persistence.port}") final int port) {
		return new RemoteFactoryPersistenceManager(null, host, port);
	}

	/**
	 * Creates the Kafka producers that publish the simulation events. Built
	 * here rather than from application.properties because the factory models
	 * must be turned into JSON text by the mapper above, which the properties
	 * file has no way to hand to the serializer.
	 */
	@Bean
	public ProducerFactory<String, Factory> producerFactory() {
		final Map<String, Object> config = new HashMap<>();
		config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, SimulationServiceUtils.BOOTSTRAP_SERVERS);

		final JsonSerializer<Factory> factorySerializer = new JsonSerializer<>(objectMapper());

		return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), factorySerializer);
	}

	@Bean
	@Primary
	public KafkaTemplate<String, Factory> kafkaTemplate() {
		return new KafkaTemplate<>(producerFactory());
	}
}
