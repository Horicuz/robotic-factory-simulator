package fr.tp.inf112.projects.robotsim.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.robotsim.app.SimulatorApplication;
import fr.tp.inf112.projects.robotsim.json.FactoryModelObjectMapper;
import fr.tp.inf112.projects.robotsim.model.Component;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.Robot;
import fr.tp.inf112.projects.robotsim.model.path.AbstractFactoryPathFinder;

/**
 * Checks that a factory model survives a conversion to JSON text and back.
 *
 * Running this is far quicker than starting the whole distributed simulator, so
 * it is the place to come back to whenever a model class is changed.
 */
public class TestRobotSimSerializationJSON {

	private static final Logger LOGGER = Logger.getLogger(TestRobotSimSerializationJSON.class.getName());

	private final ObjectMapper objectMapper;

	public TestRobotSimSerializationJSON() {
		objectMapper = FactoryModelObjectMapper.newObjectMapper();
	}

	/**
	 * Returns the factory model of the simulator after a conversion to JSON text
	 * and back, which is the model the simulator is run with to check that the
	 * parsed classes behave like the original ones.
	 */
	public Factory roundTrippedFactoryModel() throws JsonProcessingException {
		return roundTrip(SimulatorApplication.createFactoryModel());
	}

	private Factory roundTrip(final Factory factoryModel) throws JsonProcessingException {
		final String factoryAsJsonString = objectMapper.writeValueAsString(factoryModel);

		LOGGER.fine(factoryAsJsonString);

		return objectMapper.readValue(factoryAsJsonString, Factory.class);
	}

	/**
	 * The same round trip, run through the shared mapper rather than the one of
	 * this test, which is how {@code SimulatorApplication} obtains the parsed
	 * model it can be launched with.
	 */
	@Test
	public void testTheSharedRoundTripGivesTheSameModel() throws JsonProcessingException {
		final Factory original = SimulatorApplication.createFactoryModel();
		final Factory roundTrip = FactoryModelObjectMapper.roundTrip(original);

		assertEquals(original.getName(), roundTrip.getName());
		assertEquals(original.getComponents().size(), roundTrip.getComponents().size());
	}

	@Test
	public void testSerialization() throws JsonProcessingException {
		final Factory original = SimulatorApplication.createFactoryModel();
		final Factory roundTrip = roundTrip(original);

		LOGGER.info(roundTrip.toString());

		assertEquals(original.getName(), roundTrip.getName());
		assertEquals(original.getWidth(), roundTrip.getWidth());
		assertEquals(original.getHeight(), roundTrip.getHeight());
		assertEquals(original.getPathResolution(), roundTrip.getPathResolution());
		assertEquals(original.getComponents().size(), roundTrip.getComponents().size());
	}

	/**
	 * The viewer reads this flag to know whether the remote simulation is still
	 * running, so it must not be dropped on the way.
	 */
	@Test
	public void testSimulationStartedIsSerialized() throws JsonProcessingException {
		final Factory original = SimulatorApplication.createFactoryModel();
		assertFalse(roundTrip(original).isSimulationStarted());

		original.startSimulation();
		try {
			assertTrue(roundTrip(original).isSimulationStarted());
		}
		finally {
			original.stopSimulation();
		}
	}

	/**
	 * A component is referenced from several places at once. The parsed model has
	 * to share those objects, otherwise a robot would be heading for a machine
	 * that is not the one held by the factory.
	 */
	@Test
	public void testComponentsAreSharedAndNotCopied() throws JsonProcessingException {
		final Factory roundTrip = roundTrippedFactoryModel();
		final Robot robot = firstRobot(roundTrip);

		assertNotNull(robot);
		assertEquals(2, robot.getTargetComponents().size());

		for (final Component targetComponent : robot.getTargetComponents()) {
			assertTrue(roundTrip.getComponents().contains(targetComponent),
					   "The target " + targetComponent.getName() + " is not a component of the factory.");
		}
	}

	/**
	 * The components and their path finder must point back at the very factory
	 * they were parsed with.
	 */
	@Test
	public void testBackReferencesAreRestored() throws JsonProcessingException {
		final Factory roundTrip = roundTrippedFactoryModel();
		final Robot robot = firstRobot(roundTrip);

		assertNotNull(robot);
		assertNotNull(robot.getBattery());
		assertNotNull(robot.getPathFinder());
		assertSame(roundTrip, ((AbstractFactoryPathFinder<?, ?>) robot.getPathFinder()).getFactoryModel());
	}

	private Robot firstRobot(final Factory factoryModel) {
		for (final Component component : factoryModel.getComponents()) {
			if (component instanceof final Robot robot) {
				return robot;
			}
		}

		return null;
	}
}
