package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.fasterxml.jackson.annotation.JsonSetter;

import fr.tp.inf112.projects.canvas.controller.Observable;
import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.Figure;
import fr.tp.inf112.projects.canvas.model.Style;
import fr.tp.inf112.projects.robotsim.model.motion.Motion;
import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

public class Factory extends Component implements Canvas, Observable {

	private static final long serialVersionUID = 5156526483612458192L;
	
	private static final ComponentStyle DEFAULT = new ComponentStyle(5.0f);

	private static final transient Logger LOGGER = Logger.getLogger(Factory.class.getName());

	@JsonManagedReference
    private final List<Component> components;

	// Tells the observers that the model changed. Which one is used depends on
	// where the observers are, so it belongs to the running program and is
	// never transferred with the model.
	@JsonIgnore
	private transient FactoryModelChangedNotifier notifier;

	// Written by the GUI thread, read by every component thread
	private transient volatile boolean simulationStarted;
	
	private int pathResolution;

	/**
	 * Required by Jackson, which instantiates the factory before populating it.
	 */
	public Factory() {
		this(0, 0, null, 0);
	}

	public Factory(final int width,
				   final int height,
				   final String name,
				   final int pathResolution) {
		super(null, new RectangularShape(0, 0, width, height), name);
		
		this.pathResolution = pathResolution;
		components = new ArrayList<>();
		notifier = new LocalFactoryModelChangedNotifier();
		simulationStarted = false;
	}
	
	/**
	 * The notifier is transient, so a model read back from the persistence layer
	 * comes without one. The local notifier is the one a model starts with.
	 */
	@JsonIgnore
	public FactoryModelChangedNotifier getNotifier() {
		if (notifier == null) {
			notifier = new LocalFactoryModelChangedNotifier();
		}

		return notifier;
	}

	public void setNotifier(final FactoryModelChangedNotifier notifier) {
		this.notifier = notifier;
	}

	@Override
	public boolean addObserver(Observer observer) {
		return getNotifier().addObserver(observer);
	}

	@Override
	public boolean removeObserver(Observer observer) {
		return getNotifier().removeObserver(observer);
	}

	public void notifyObservers() {
		// Nobody can be observing a model that has no notifier yet
		if (notifier != null) {
			notifier.notifyObservers();
		}
	}
	
	public boolean addComponent(final Component component) {
		if (components.add(component)) {
			notifyObservers();
			
			return true;
		}
		
		return false;
	}

	public boolean removeComponent(final Component component) {
		if (components.remove(component)) {
			notifyObservers();
			
			return true;
		}
		
		return false;
	}

	public List<Component> getComponents() {
		return components;
	}

	@JsonIgnore
	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Override
	public Collection<Figure> getFigures() {
		return (Collection) components;
	}
	
	public int getPathResolution() {
		return pathResolution;
	}

	public void setPathResolution(int pathResolution) {
		this.pathResolution = pathResolution;
	}

	@Override
	public String toString() {
		return super.toString() + " components=" + components + "]";
	}
	
	@JsonIgnore
	@Override
	public boolean isSimulationStarted() {
		return simulationStarted;
	}

	@JsonGetter("simulationStarted")
	public boolean getMySimulationStarted() {
		return simulationStarted;
	}

	@JsonSetter("simulationStarted")
	public void setMySimulationStarted(final boolean simulationStarted) {
		this.simulationStarted = simulationStarted;
	}

	public void startSimulation() {
		if (!isSimulationStarted()) {
			LOGGER.info("Starting the simulation of factory '" + getName() + "'.");

			this.simulationStarted = true;
			notifyObservers();

			// Each component now loops in its own thread
			behave();
		}
	}

	public void stopSimulation() {
		if (isSimulationStarted()) {
			LOGGER.info("Stopping the simulation of factory '" + getName() + "'.");

			this.simulationStarted = false;

			notifyObservers();
		}
	}

	@Override
	public boolean behave() {
		boolean behaved = true;
		
		for (final Component component : getComponents()) {
			LOGGER.fine("Starting a thread for component '" + component.getName() + "'.");

			new Thread(component, component.getName()).start();
		}

		return behaved;
	}

	/**
	 * Checks that the target position is free and moves the component there in one atomic
	 * step, so that two components cannot take the same position at the same time.
	 */
	public synchronized int moveComponent(final Motion motion,
										  final Component movingComponent) {
		final Position targetPosition = motion.getTargetPosition();
		final PositionedShape targetShape = new RectangularShape(targetPosition.getxCoordinate(),
																 targetPosition.getyCoordinate(),
																 2,
																 2);

		if (hasMobileComponentAt(targetShape, movingComponent)) {
			return 0;
		}

		return motion.moveToTarget();
	}
	
	@JsonIgnore
	@Override
	public Style getStyle() {
		return DEFAULT;
	}
	
	public boolean hasObstacleAt(final PositionedShape shape) {
		for (final Component component : getComponents()) {
			if (component.overlays(shape) && !component.canBeOverlayed(shape)) {
				return true;
			}
		}
		
		return false;
	}
	
	public boolean hasMobileComponentAt(final PositionedShape shape,
										final Component movingComponent) {
		for (final Component component : getComponents()) {
			if (component != movingComponent && component.isMobile() && component.overlays(shape)) {
				return true;
			}
		}
		
		return false;
	}
	
	public Component getMobileComponentAt(	final Position position,
											final Component ignoredComponent) {
		if (position == null) {
			return null;
		}
		
		return getMobileComponentAt(new RectangularShape(position.getxCoordinate(), position.getyCoordinate(), 2, 2), ignoredComponent);
	}
	
	public Component getMobileComponentAt(	final PositionedShape shape,
											final Component ignoredComponent) {
		if (shape == null) {
			return null;
		}
		
		for (final Component component : getComponents()) {
			if (component != ignoredComponent && component.isMobile() && component.overlays(shape)) {
				return component;
			}
		}
		
		return null;
	}
}
