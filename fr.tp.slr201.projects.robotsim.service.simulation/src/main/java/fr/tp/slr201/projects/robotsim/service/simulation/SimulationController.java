package fr.tp.slr201.projects.robotsim.service.simulation;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.net.RemoteFactoryPersistenceManager;

/**
 * Runs the simulation of the robotic factory models on behalf of the simulator
 * user interface, which only displays them.
 *
 * Every method is a GET so that the service can be exercised straight from a
 * web browser while developing.
 */
@RestController
@RequestMapping("/simulation")
public class SimulationController {

	private static final Logger LOGGER = LoggerFactory.getLogger(SimulationController.class);

	/**
	 * The models being simulated, by identifier. A map that several request
	 * threads may touch at the same time, hence the concurrent implementation.
	 */
	private final Map<String, Factory> simulatedFactoryModels = new ConcurrentHashMap<>();

	private final RemoteFactoryPersistenceManager persistenceManager;

	public SimulationController(final RemoteFactoryPersistenceManager persistenceManager) {
		this.persistenceManager = persistenceManager;
	}

	/**
	 * Reads the model from the persistence server, keeps it among the simulated
	 * ones and starts simulating it.
	 *
	 * @return whether the simulation is now running
	 */
	@GetMapping("/start/{canvasId}")
	public boolean startSimulation(@PathVariable("canvasId") final String canvasId) {
		LOGGER.info("Starting the simulation of the factory model '{}'.", canvasId);

		Factory factoryModel = simulatedFactoryModels.get(canvasId);

		if (factoryModel == null) {
			try {
				factoryModel = (Factory) persistenceManager.read(canvasId);
			}
			catch (final IOException ex) {
				LOGGER.warn("Could not read the factory model '" + canvasId + "'.", ex);

				return false;
			}

			factoryModel.setId(canvasId);
			simulatedFactoryModels.put(canvasId, factoryModel);

			LOGGER.info("Read the factory model '{}' with {} components.",
						canvasId, factoryModel.getComponents().size());
		}

		factoryModel.startSimulation();

		LOGGER.info("The simulation of '{}' is running.", canvasId);

		return factoryModel.isSimulationStarted();
	}

	/**
	 * The factory model as it currently stands, which the simulator asks for
	 * repeatedly to refresh its display.
	 */
	@GetMapping("/{canvasId}")
	public Factory getFactoryModel(@PathVariable("canvasId") final String canvasId) {
		final Factory factoryModel = simulatedFactoryModels.get(canvasId);

		if (factoryModel == null) {
			LOGGER.warn("No factory model '{}' is being simulated.", canvasId);

			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
											  "The factory model '" + canvasId + "' is not being simulated.");
		}

		LOGGER.debug("Returning the factory model '{}'.", canvasId);

		return factoryModel;
	}

	/**
	 * Stops the simulation, keeping the model so that it can be started again.
	 *
	 * @return whether the simulation was running and is now stopped
	 */
	@GetMapping("/stop/{canvasId}")
	public boolean stopSimulation(@PathVariable("canvasId") final String canvasId) {
		LOGGER.info("Stopping the simulation of the factory model '{}'.", canvasId);

		final Factory factoryModel = simulatedFactoryModels.get(canvasId);

		if (factoryModel == null) {
			LOGGER.warn("No factory model '{}' is being simulated.", canvasId);

			return false;
		}

		factoryModel.stopSimulation();

		return !factoryModel.isSimulationStarted();
	}
}
