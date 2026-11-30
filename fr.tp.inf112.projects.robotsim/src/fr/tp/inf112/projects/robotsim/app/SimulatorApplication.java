package fr.tp.inf112.projects.robotsim.app;

import java.awt.Component;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.SwingUtilities;

import com.fasterxml.jackson.core.JsonProcessingException;

import fr.tp.inf112.projects.canvas.model.CanvasPersistenceManager;
import fr.tp.inf112.projects.canvas.model.impl.BasicPoint;
import fr.tp.inf112.projects.canvas.view.CanvasViewer;
import fr.tp.inf112.projects.canvas.view.FileCanvasChooser;
import fr.tp.inf112.projects.robotsim.json.FactoryModelObjectMapper;
import fr.tp.inf112.projects.robotsim.model.Area;
import fr.tp.inf112.projects.robotsim.model.Battery;
import fr.tp.inf112.projects.robotsim.model.ChargingStation;
import fr.tp.inf112.projects.robotsim.model.Conveyor;
import fr.tp.inf112.projects.robotsim.model.Door;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryPersistenceManager;
import fr.tp.inf112.projects.robotsim.model.Machine;
import fr.tp.inf112.projects.robotsim.model.Robot;
import fr.tp.inf112.projects.robotsim.model.Room;
import fr.tp.inf112.projects.robotsim.model.path.CustomDijkstraFactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.path.FactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.path.JGraphTDijkstraFactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.shapes.BasicPolygonShape;
import fr.tp.inf112.projects.robotsim.model.shapes.CircularShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;
import fr.tp.inf112.projects.robotsim.net.RemoteFactoryPersistenceManager;
import fr.tp.inf112.projects.robotsim.net.RemoteFileCanvasChooser;

public class SimulatorApplication {

	private static final Logger LOGGER = Logger.getLogger(SimulatorApplication.class.getName());

	/**
	 * Whether the factory models are stored on the persistence server or on the
	 * local file system. Set it to false to run the simulator on its own, without
	 * the server, which is handy to check that the simulator itself still works.
	 */
	private static final boolean USE_REMOTE_PERSISTENCE = true;

	/**
	 * Whether the simulation runs on the simulation microservice or in this
	 * process. Set it to false to run the simulator the way it was before the
	 * simulation was distributed, which is the quickest way to tell a problem
	 * of the model apart from a problem of the distribution.
	 */
	private static final boolean USE_REMOTE_SIMULATION = true;

	/**
	 * Whether the remotely simulated model is followed through the events the
	 * simulation service publishes to Kafka, or by polling the service. Set it
	 * to false to run the simulator the way it was before Kafka, which needs
	 * neither Zookeeper nor the Kafka broker to be running.
	 */
	private static final boolean USE_KAFKA_EVENTS = true;

	/**
	 * Whether the simulator starts with the factory model built below, or with
	 * that same model after a conversion to JSON text and back. Set it to true
	 * to check that a model which went through the JSON layer behaves like the
	 * original one, since that is the state the viewer receives it in once the
	 * simulation runs on the simulation service.
	 */
	private static final boolean USE_ROUND_TRIPPED_MODEL = false;


	public static void main(String[] args) {
		LOGGER.info("Starting the robot simulator...");

		LOGGER.config("With parameters " + Arrays.toString(args) + ".");

		final Factory factory = USE_ROUND_TRIPPED_MODEL ? createRoundTrippedFactoryModel()
														: createFactoryModel();

		SwingUtilities.invokeLater(new Runnable() {

			@Override
	        public void run() {
				final CanvasPersistenceManager persistenceManager = USE_REMOTE_PERSISTENCE
																	? newRemotePersistenceManager()
																	: newLocalPersistenceManager();
				final Component factoryViewer = new CanvasViewer(newController(factory, persistenceManager));

				// Both choosers need the viewer as the parent of their dialog boxes
				((FileCanvasChooser) persistenceManager.getCanvasChooser()).setViewer(factoryViewer);
			}
		});
	}

	/**
	 * The controller the viewer drives, which decides where the simulation runs.
	 */
	private static SimulatorController newController(final Factory factory,
													 final CanvasPersistenceManager persistenceManager) {
		if (USE_REMOTE_SIMULATION) {
			LOGGER.config("Running the simulation on the simulation service, following it "
						  + (USE_KAFKA_EVENTS ? "through Kafka events." : "by polling the service."));

			return new RemoteSimulatorController(factory, persistenceManager, USE_KAFKA_EVENTS);
		}

		LOGGER.config("Running the simulation in this process.");

		return new SimulatorController(factory, persistenceManager);
	}

	/**
	 * The factory model after a conversion to JSON text and back. Falls back on
	 * the model itself if it could not be converted, so that the simulator
	 * still starts and the trace says what went wrong.
	 */
	public static Factory createRoundTrippedFactoryModel() {
		LOGGER.config("Using the factory model parsed back from JSON text.");

		try {
			return FactoryModelObjectMapper.roundTrip(createFactoryModel());
		}
		catch (final JsonProcessingException ex) {
			LOGGER.log(Level.SEVERE, "Could not convert the factory model to JSON text and back.", ex);

			return createFactoryModel();
		}
	}

	/**
	 * Builds the factory model that the simulator starts with.
	 */
	public static Factory createFactoryModel() {
		final Factory factory = new Factory(200, 200, "Simple Test Puck Factory", 5);
		final Room room1 = new Room(factory, new RectangularShape(20, 20, 75, 75), "Production Room 1");
		new Door(room1, Room.WALL.BOTTOM, 10, 20, true, "Entrance");
		final Area area1 = new Area(room1, new RectangularShape(35, 35, 50, 50), "Production Area 1");
		final Machine machine1 = new Machine(area1, new RectangularShape(50, 50, 15, 15), "Machine 1");

		final Room room2 = new Room(factory, new RectangularShape( 120, 22, 75, 75 ), "Production Room 2");
		new Door(room2, Room.WALL.LEFT, 10, 20, true, "Entrance");
		final Area area2 = new Area(room2, new RectangularShape( 135, 35, 50, 50 ), "Production Area 1");
		final Machine machine2 = new Machine(area2, new RectangularShape( 150, 50, 15, 15 ), "Machine 1");
		
		final int baselineSize = 3;
		final int xCoordinate = 10;
		final int yCoordinate = 165;
		final int width =  10;
		final int height = 30;
		final BasicPolygonShape conveyorShape = new BasicPolygonShape();
		conveyorShape.addPoint(new BasicPoint(xCoordinate, yCoordinate));
		conveyorShape.addPoint(new BasicPoint(xCoordinate + width, yCoordinate));
		conveyorShape.addPoint(new BasicPoint(xCoordinate + width, yCoordinate + height - baselineSize));
		conveyorShape.addPoint(new BasicPoint(xCoordinate + width + baselineSize, yCoordinate + height - baselineSize));
		conveyorShape.addPoint(new BasicPoint(xCoordinate + width + baselineSize, yCoordinate + height));
		conveyorShape.addPoint(new BasicPoint(xCoordinate - baselineSize, yCoordinate + height));
		conveyorShape.addPoint(new BasicPoint(xCoordinate - baselineSize, yCoordinate + height - baselineSize));
		conveyorShape.addPoint(new BasicPoint(xCoordinate, yCoordinate + height - baselineSize));
		final Conveyor conveyor1 = new Conveyor(factory, conveyorShape, "Conveyor 1");

		final Room chargingRoom = new Room(factory, new RectangularShape(125, 125, 50, 50), "Charging Room");
		new Door(chargingRoom, Room.WALL.RIGHT, 10, 20, false, "Entrance");
		final ChargingStation chargingStation = new ChargingStation(factory, new RectangularShape(150, 145, 15, 15), "Charging Station");

		final int factoryPathResolution = factory.getPathResolution();
		final FactoryPathFinder jgraphPahtFinder = new JGraphTDijkstraFactoryPathFinder(factory, factoryPathResolution);
		final Robot robot1 = new Robot(factory, jgraphPahtFinder, new CircularShape(5, 5, 2), new Battery(10), "Robot 1");
		

		final FactoryPathFinder customPathFinder = new CustomDijkstraFactoryPathFinder(factory, factoryPathResolution);
		final Robot robot2 = new Robot(factory, customPathFinder, new CircularShape(45, 5, 2), new Battery(10), "Robot 2");
		
		robot1.addTargetComponent(machine1);
		robot2.addTargetComponent(machine1);
		
		robot1.addTargetComponent(machine2);
		robot2.addTargetComponent(machine2);

		return factory;
	}

	/**
	 * Stores the factory models in files of the local file system.
	 */
	private static CanvasPersistenceManager newLocalPersistenceManager() {
		LOGGER.config("Using the local persistence layer.");

		return new FactoryPersistenceManager(new FileCanvasChooser("factory", "Puck Factory"));
	}

	/**
	 * Stores the factory models on the persistence server, which must be running.
	 */
	private static CanvasPersistenceManager newRemotePersistenceManager() {
		LOGGER.config("Using the remote persistence layer.");

		final RemoteFileCanvasChooser canvasChooser = new RemoteFileCanvasChooser("factory", "Puck Factory");
		final RemoteFactoryPersistenceManager persistenceManager = new RemoteFactoryPersistenceManager(canvasChooser);

		// The chooser asks the server which models it holds, so it needs the
		// manager, which in turn needs the chooser: hence the setter
		canvasChooser.setPersistenceManager(persistenceManager);

		return persistenceManager;
	}
}
