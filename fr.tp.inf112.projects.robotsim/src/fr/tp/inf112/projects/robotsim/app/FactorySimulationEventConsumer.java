package fr.tp.inf112.projects.robotsim.app;

import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;

import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.net.SimulationServiceUtils;

/**
 * Receives the events the simulation microservice publishes whenever the
 * simulated model changes, and hands the JSON text of the model they carry to
 * the remote simulator controller, which parses it and refreshes the viewer.
 */
public class FactorySimulationEventConsumer {

	private static final Logger LOGGER = Logger.getLogger(FactorySimulationEventConsumer.class.getName());

	private final KafkaConsumer<String, String> consumer;

	private final RemoteSimulatorController controller;

	public FactorySimulationEventConsumer(final RemoteSimulatorController controller) {
		this.controller = controller;

		final Properties props = SimulationServiceUtils.getDefaultConsumerProperties();

		// A group of its own, reading only what is published from now on. With
		// the shared group and 'earliest', a new run would first replay the
		// events of the earlier runs, among which the one saying the simulation
		// stopped, and would end at once. The model as it stands when following
		// starts is read from the service beforehand.
		props.put(ConsumerConfig.GROUP_ID_CONFIG, props.get(ConsumerConfig.GROUP_ID_CONFIG) + "-" + UUID.randomUUID());
		props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
		props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

		props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

		this.consumer = new KafkaConsumer<>(props);

		final String topicName = SimulationServiceUtils.getTopicName((Factory) controller.getCanvas());
		this.consumer.subscribe(Collections.singletonList(topicName));

		LOGGER.info("Following the simulation events of topic '" + topicName + "'.");
	}

	/**
	 * Hands every event received to the controller until the simulation stops,
	 * which the last event received says, or until {@link #stop()} is called.
	 */
	public void consumeMessages() {
		try {
			while (controller.isAnimationRunning()) {
				final ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(100));

				for (final ConsumerRecord<String, String> record : records) {
					LOGGER.fine("Received JSON Factory text '" + record.value() + "'.");

					controller.setCanvas(record.value());
				}
			}
		}
		catch (final WakeupException ex) {
			// Asked to stop by another thread, see stop()
		}
		finally {
			consumer.close();
		}
	}

	/**
	 * Makes {@link #consumeMessages()} return even if no event says that the
	 * simulation stopped. The only consumer method that may be called from
	 * another thread.
	 */
	public void stop() {
		consumer.wakeup();
	}
}
