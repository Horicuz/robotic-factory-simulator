package fr.tp.inf112.projects.robotsim.app;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.CanvasPersistenceManager;
import fr.tp.inf112.projects.robotsim.json.FactoryModelObjectMapper;
import fr.tp.inf112.projects.robotsim.model.Factory;

/**
 * Controller that leaves the simulation to the remote simulation microservice
 * instead of running it in this process.
 *
 * The observer mechanism cannot reach across machines, so once the simulation
 * is started this controller polls the service for a fresh model and hands it
 * to the viewer, which is then the only thing this program still does with the
 * factory.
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

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager) {
		this(factoryModel, persistenceManager, DEFAULT_HOST, DEFAULT_PORT);
	}

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager,
									 final String host,
									 final int port) {
		super(factoryModel, persistenceManager);

		this.host = host;
		this.port = port;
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

		try {
			if (!Boolean.parseBoolean(get("/simulation/start/" + canvasId))) {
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

		// The updating loop ends on its own, as the next model read from the
		// service carries a simulation that is no longer started
	}

	/**
	 * Replaces the displayed model by a fresh one from the service, until the
	 * remote simulation stops.
	 */
	private void updateViewer() {
		try {
			// Read once before testing the flag: the model currently displayed is
			// the local one, which knows nothing about the remote simulation
			setCanvas(readRemoteFactoryModel());

			while (getFactoryModel().isSimulationStarted()) {
				setCanvas(readRemoteFactoryModel());

				Thread.sleep(REFRESH_PERIOD);
			}

			LOGGER.info("The remote simulation has stopped.");
		}
		catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		catch (final IOException | URISyntaxException ex) {
			LOGGER.log(Level.WARNING, "Could not refresh the factory model.", ex);
		}
	}

	private Factory readRemoteFactoryModel() throws IOException, InterruptedException, URISyntaxException {
		return objectMapper.readValue(get("/simulation/" + getFactoryModel().getId()), Factory.class);
	}

	/**
	 * {@inheritDoc}
	 *
	 * The model that arrives from the service is a brand new object, which no
	 * viewer observes yet. The observers of the model being replaced are moved
	 * onto it and told to refresh, which is what makes the display follow the
	 * remote simulation.
	 */
	@Override
	public void setCanvas(final Canvas canvasModel) {
		final List<Observer> observers = getFactoryModel().getObservers();

		super.setCanvas(canvasModel);

		for (final Observer observer : observers) {
			getFactoryModel().addObserver(observer);
		}

		getFactoryModel().notifyObservers();
	}

	/**
	 * Sends a GET request to the simulation service and returns its answer.
	 */
	private String get(final String path) throws IOException, InterruptedException, URISyntaxException {
		// Building the URI this way encodes the characters that are not allowed
		// in a URL, such as those a model name may contain
		final URI uri = new URI("http", null, getHost(), getPort(), path, null, null);

		final HttpRequest request = HttpRequest.newBuilder().uri(uri).GET().build();
		final HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			throw new IOException("The simulation service answered " + response.statusCode()
								  + " to " + uri + ".");
		}

		return response.body();
	}
}
