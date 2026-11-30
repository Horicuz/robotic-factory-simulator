package fr.tp.inf112.projects.robotsim.net;

import java.util.Properties;

import org.apache.kafka.clients.consumer.ConsumerConfig;

import fr.tp.inf112.projects.robotsim.model.Factory;

/**
 * The Kafka settings that the simulation microservice, which publishes the
 * simulation events, and the simulator, which consumes them, must agree on.
 * It lives in the simulator project because both projects can use it there.
 */
public class SimulationServiceUtils {

	public static final String BOOTSTRAP_SERVERS = "localhost:9092";

	private static final String GROUP_ID = "Factory-Simulation-Group";

	private static final String AUTO_OFFSET_RESET = "earliest";

	private static final String TOPIC = "simulation-topic-";

	private SimulationServiceUtils() {
		// Only static members
	}

	/**
	 * The topic the events of the given model are published to. Both sides go
	 * through this method so that they always use the same name.
	 */
	public static String getTopicName(final Factory factoryModel) {
		// Kafka only accepts letters, digits, '.', '_' and '-' in a topic name,
		// whereas a model name may contain anything the user typed
		return TOPIC + factoryModel.getId().replaceAll("[^a-zA-Z0-9._-]", "_");
	}

	public static Properties getDefaultConsumerProperties() {
		final Properties props = new Properties();
		props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP_SERVERS);
		props.put(ConsumerConfig.GROUP_ID_CONFIG, GROUP_ID);
		props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, AUTO_OFFSET_RESET);

		return props;
	}
}
