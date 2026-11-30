package fr.tp.inf112.projects.robotsim.app;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.apache.kafka.common.KafkaException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.CanvasPersistenceManager;
import fr.tp.inf112.projects.robotsim.json.FactoryModelObjectMapper;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.LocalFactoryModelChangedNotifier;

/**
 * Controller that leaves the simulation to the remote simulation microservice
 * instead of running it in this process.
 *
 * The observer mechanism cannot reach across machines, so once the simulation
 * is started this controller hands the viewer every fresh model it gets, which
 * is then the only thing this program still does with the factory. It gets
 * them either by polling the service, or from the events the service publishes
 * to Kafka whenever the model changes.
 */
public class RemoteSimulatorController extends SimulatorController {

	private static final Logger LOGGER = Logger.getLogger(RemoteSimulatorController.class.getName());

	public static final String DEFAULT_HOST = "localhost";

	public static final int DEFAULT_PORT = 8080;

	/**
	 * The name the factory model built at startup is stored under, when the
	 * simulation is started before the model has ever been saved.
	 */
	public static final String DEFAULT_CANVAS_ID = "factory.factory";

	/** How often a fresh model is asked for, in milliseconds. */
	private static final long REFRESH_PERIOD = 100;

	private final String host;

	private final int port;

	private final HttpClient httpClient;

	private final ObjectMapper objectMapper;

	/** Whether the fresh models come from Kafka events rather than polling. */
	private final boolean useKafkaEvents;

	/** The consumer of the events, while the simulation is followed that way. */
	private volatile FactorySimulationEventConsumer eventConsumer;

	/** Whether the simulation was asked to stop since it was last started. */
	private volatile boolean stopRequested;

	/**
	 * The viewers observing the displayed model. Every model received from the
	 * service is a new object, so the observers are kept here rather than on
	 * the model, which spares moving them from one model to the next.
	 */
	private final LocalFactoryModelChangedNotifier localNotifier = new LocalFactoryModelChangedNotifier();

	/**
	 * Whether the viewer shows the model as the service stopped simulating it,
	 * in which case starting again resumes the simulation where it stopped.
	 * Once the viewer is given any other model, such as one just opened, the
	 * service reads the model afresh from the persistence server instead.
	 */
	private volatile boolean showsStoppedRemoteModel;

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager) {
		this(factoryModel, persistenceManager, false);
	}

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager,
									 final boolean useKafkaEvents) {
		this(factoryModel, persistenceManager, DEFAULT_HOST, DEFAULT_PORT, useKafkaEvents);
	}

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager,
									 final String host,
									 final int port) {
		this(factoryModel, persistenceManager, host, port, false);
	}

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager,
									 final String host,
									 final int port,
									 final boolean useKafkaEvents) {
		super(factoryModel, persistenceManager);

		this.host = host;
		this.port = port;
		this.useKafkaEvents = useKafkaEvents;
		httpClient = HttpClient.newHttpClient();
		objectMapper = FactoryModelObjectMapper.newObjectMapper();
	}

	public String getHost() {
		return host;
	}

	public int getPort() {
		return port;
	}

	private Factory getFactoryModel() {
		return (Factory) getCanvas();
	}

	/**
	 * {@inheritDoc}
	 *
	 * Asks the service to simulate the model, then starts following it.
	 */
	@Override
	public void startAnimation() {
		final String canvasId = canvasIdForSimulation();

		if (canvasId == null) {
			return;
		}

		stopRequested = false;

		// Resume the copy the service stopped only if that is what is displayed
		final String query = showsStoppedRemoteModel ? "resume=true" : null;

		try {
			if (!Boolean.parseBoolean(get("/simulation/start/" + canvasId, query))) {
				LOGGER.warning("The simulation service refused to simulate '" + canvasId + "'.");

				return;
			}
		}
		catch (final IOException | InterruptedException | URISyntaxException ex) {
			LOGGER.log(Level.WARNING, "Could not start the remote simulation of '" + canvasId + "'.", ex);

			return;
		}

		LOGGER.info("The simulation service is simulating '" + canvasId + "'.");

		// On its own thread: the viewer calls this one and must stay responsive
		final Thread updaterThread = new Thread(this::updateViewer, "Remote factory model updater");
		updaterThread.setDaemon(true);
		updaterThread.start();
	}

	/**
	 * The identifier the service looks the model up by.
	 *
	 * The model built at startup deliberately has none, so that saving it still
	 * asks for a name, which is what the persistence layer of the previous
	 * exercise is there to show. The service can only find a model the
	 * persistence server holds, so a model that was never saved is stored under
	 * a default name the first time its simulation is started.
	 *
	 * @return the identifier, or null if the model could not be stored
	 */
	private String canvasIdForSimulation() {
		final String canvasId = getFactoryModel().getId();

		if (canvasId != null) {
			return canvasId;
		}

		getFactoryModel().setId(DEFAULT_CANVAS_ID);

		try {
			getPersistenceManager().persist(getFactoryModel());

			LOGGER.info("The factory model had no name, so it was stored as '"
						+ DEFAULT_CANVAS_ID + "' for the simulation service to read.");

			return DEFAULT_CANVAS_ID;
		}
		catch (final IOException ex) {
			LOGGER.log(Level.WARNING, "Could not store the factory model for the simulation service.", ex);

			// Leave it without a name, so that saving still asks for one
			getFactoryModel().setId(null);

			return null;
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void stopAnimation() {
		final String canvasId = getFactoryModel().getId();

		try {
			get("/simulation/stop/" + canvasId);

			LOGGER.info("Asked the simulation service to stop simulating '" + canvasId + "'.");
		}
		catch (final IOException | InterruptedException | URISyntaxException ex) {
			LOGGER.log(Level.WARNING, "Could not stop the remote simulation of '" + canvasId + "'.", ex);
		}

		// The updating loop ends on its own, as the next model received from
		// the service carries a simulation that is no longer started. The event
		// consumer is woken up all the same, in case that event never comes.
		stopRequested = true;

		final FactorySimulationEventConsumer consumer = eventConsumer;

		if (consumer != null) {
			consumer.stop();
		}
	}

	/**
	 * Replaces the displayed model by a fresh one from the service, until the
	 * remote simulation stops.
	 */
	private void updateViewer() {
		try {
			// Read once before testing the flag: the model currently displayed is
			// the local one, which knows nothing about the remote simulation
			showRemoteFactoryModel(readRemoteFactoryModel());

			if (!useKafkaEvents || !followSimulationEvents()) {
				while (getFactoryModel().isSimulationStarted()) {
					showRemoteFactoryModel(readRemoteFactoryModel());

					Thread.sleep(REFRESH_PERIOD);
				}
			}

			showsStoppedRemoteModel = true;

			LOGGER.info("The remote simulation has stopped.");
		}
		catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		catch (final IOException | URISyntaxException ex) {
			LOGGER.log(Level.WARNING, "Could not refresh the factory model.", ex);
		}
	}

	/**
	 * Follows the simulation through the events the service publishes to Kafka,
	 * until it stops.
	 *
	 * @return false if Kafka could not be used, in which case the caller polls
	 * 		   the service instead
	 */
	private boolean followSimulationEvents() throws IOException, InterruptedException, URISyntaxException {
		try {
			eventConsumer = new FactorySimulationEventConsumer(this);

			// The simulation may have been stopped while the consumer was created
			if (stopRequested) {
				eventConsumer.stop();
			}

			eventConsumer.consumeMessages();
		}
		catch (final KafkaException ex) {
			LOGGER.log(Level.WARNING, "Could not follow the simulation events, polling the service instead.", ex);

			return false;
		}
		finally {
			eventConsumer = null;
		}

		// The last event may not have been received if the consumer was woken
		// up first, so show the model as the service stopped it
		showRemoteFactoryModel(readRemoteFactoryModel());

		return true;
	}

	/**
	 * Parses the JSON text of a model received in a simulation event and shows
	 * that model, as the canvas viewer does not know about JSON.
	 */
	public void setCanvas(final String factoryModelJson) {
		try {
			showRemoteFactoryModel(objectMapper.readValue(factoryModelJson, Factory.class));
		}
		catch (final JsonProcessingException ex) {
			LOGGER.log(Level.WARNING, "Could not parse the factory model of a simulation event.", ex);
		}
	}

	private Factory readRemoteFactoryModel() throws IOException, InterruptedException, URISyntaxException {
		return objectMapper.readValue(get("/simulation/" + getFactoryModel().getId()), Factory.class);
	}

	/**
	 * {@inheritDoc}
	 *
	 * The viewer registers with the controller, which keeps it in its own
	 * notifier rather than on the model.
	 */
	@Override
	public boolean addObserver(final Observer observer) {
		return localNotifier.addObserver(observer);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public boolean removeObserver(final Observer observer) {
		return localNotifier.removeObserver(observer);
	}

	/**
	 * {@inheritDoc}
	 *
	 * Called by the viewer, for instance with a model just opened, which the
	 * next start must then simulate rather than the one stopped earlier.
	 */
	@Override
	public void setCanvas(final Canvas canvasModel) {
		showsStoppedRemoteModel = false;

		showRemoteFactoryModel(canvasModel);
	}

	/**
	 * Replaces the displayed model and tells the viewers to refresh, which is
	 * what makes the display follow the remote simulation.
	 */
	private void showRemoteFactoryModel(final Canvas canvasModel) {
		super.setCanvas(canvasModel);

		localNotifier.notifyObservers();
	}

	/**
	 * Sends a GET request to the simulation service and returns its answer.
	 */
	private String get(final String path) throws IOException, InterruptedException, URISyntaxException {
		return get(path, null);
	}

	/**
	 * Sends a GET request with the given query, which may be null, to the
	 * simulation service and returns its answer.
	 */
	private String get(final String path, final String query)
	throws IOException, InterruptedException, URISyntaxException {
		// Building the URI this way encodes the characters that are not allowed
		// in a URL, such as those a model name may contain
		final URI uri = new URI("http", null, getHost(), getPort(), path, query, null);

		final HttpRequest request = HttpRequest.newBuilder().uri(uri).GET().build();
		final HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			throw new IOException("The simulation service answered " + response.statusCode()
								  + " to " + uri + ".");
		}

		return response.body();
	}
}
