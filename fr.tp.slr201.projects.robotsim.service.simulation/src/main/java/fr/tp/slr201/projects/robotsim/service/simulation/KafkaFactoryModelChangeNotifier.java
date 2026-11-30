package fr.tp.slr201.projects.robotsim.service.simulation;

import java.util.concurrent.CompletableFuture;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryModelChangedNotifier;
import fr.tp.inf112.projects.robotsim.net.SimulationServiceUtils;

/**
 * Publishes the simulated factory model to a Kafka topic of its own whenever
 * it changes, instead of notifying observers directly: the viewer runs in
 * another process and follows the topic.
 */
public class KafkaFactoryModelChangeNotifier implements FactoryModelChangedNotifier {

	private static final Logger LOGGER = LoggerFactory.getLogger(KafkaFactoryModelChangeNotifier.class);

	private final Factory factoryModel;

	private final KafkaTemplate<String, Factory> simulationEventTemplate;

	private final NewTopic topic;

	public KafkaFactoryModelChangeNotifier(final Factory factoryModel,
										   final KafkaTemplate<String, Factory> simulationEventTemplate) {
		this.factoryModel = factoryModel;
		this.simulationEventTemplate = simulationEventTemplate;

		// Created on the broker by the simulation controller, see getTopic()
		topic = TopicBuilder.name(SimulationServiceUtils.getTopicName(factoryModel)).build();

		LOGGER.info("Publishing the changes of the factory model '{}' to topic '{}'.",
					factoryModel.getId(), topic.name());
	}

	/**
	 * The topic of the model, to be created on the broker before the first
	 * event is sent to it.
	 */
	public NewTopic getTopic() {
		return topic;
	}

	/**
	 * Sends the model as it now stands to the topic of the model.
	 */
	@Override
	public void notifyObservers() {
		final Message<Factory> factoryMessage = MessageBuilder.withPayload(factoryModel)
															  .setHeader(KafkaHeaders.TOPIC, topic.name())
															  .build();

		final CompletableFuture<SendResult<String, Factory>> sendResult = simulationEventTemplate.send(factoryMessage);

		// Logged rather than thrown: this runs on a Kafka thread, where an
		// exception would only be lost
		sendResult.whenComplete((result, ex) -> {
			if (ex != null) {
				LOGGER.warn("Could not publish a change of the factory model '" + factoryModel.getId() + "'.", ex);
			}
		});
	}

	/**
	 * There are no observers in this process: the viewer follows the topic.
	 */
	@Override
	public boolean addObserver(final Observer observer) {
		return false;
	}

	@Override
	public boolean removeObserver(final Observer observer) {
		return false;
	}
}
