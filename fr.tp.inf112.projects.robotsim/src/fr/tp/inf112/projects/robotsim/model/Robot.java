package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Logger;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import fr.tp.inf112.projects.canvas.model.Style;
import fr.tp.inf112.projects.canvas.model.impl.RGBColor;
import fr.tp.inf112.projects.robotsim.model.motion.Motion;
import fr.tp.inf112.projects.robotsim.model.path.FactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.shapes.CircularShape;
import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

public class Robot extends Component {
	
	private static final long serialVersionUID = -1218857231970296747L;

	private static final Style STYLE = new ComponentStyle(RGBColor.GREEN, RGBColor.BLACK, 3.0f, null);

	private static final Style BLOCKED_STYLE = new ComponentStyle(RGBColor.RED, RGBColor.BLACK, 3.0f, new float[]{4.0f});

	private static final transient Logger LOGGER = Logger.getLogger(Robot.class.getName());

	private final Battery battery;
	
	private int speed;
	
	private List<Component> targetComponents;
	
	// Rebuilt from the target list, which is the attribute that is transferred
	@JsonIgnore
	private transient Iterator<Component> targetComponentsIterator;
	
	private Component currTargetComponent;
	
	// Recomputed by the path finder, see behave()
	@JsonIgnore
	private transient Iterator<Position> currentPathPositionsIter;
	
	@JsonProperty("blocked")
	private transient boolean blocked;
	
	private Position blockedTargetPosition;
	
	private FactoryPathFinder pathFinder;

	/**
	 * Required by Jackson, which instantiates the robot before populating it.
	 */
	public Robot() {
		this(null, null, null, null, null);
	}

	public Robot(final Factory factory,
				 final FactoryPathFinder pathFinder,
				 final CircularShape shape,
				 final Battery battery,
				 final String name ) {
		super(factory, shape, name);
		
		this.pathFinder = pathFinder;
		
		this.battery = battery;
		
		targetComponents = new ArrayList<>();
		currTargetComponent = null;
		currentPathPositionsIter = null;
		speed = 5;
		blocked = false;
		blockedTargetPosition = null;
	}

	@Override
	public String toString() {
		return super.toString() + " battery=" + battery + "]";
	}

	public int getSpeed() {
		return speed;
	}

	public void setSpeed(final int speed) {
		this.speed = speed;
	}

	public Battery getBattery() {
		return battery;
	}

	public FactoryPathFinder getPathFinder() {
		return pathFinder;
	}

	public void setPathFinder(final FactoryPathFinder pathFinder) {
		this.pathFinder = pathFinder;
	}

	public boolean isBlocked() {
		return blocked;
	}

	public void setBlocked(final boolean blocked) {
		this.blocked = blocked;
	}

	public Component getCurrTargetComponent() {
		return currTargetComponent;
	}

	public void setCurrTargetComponent(final Component currTargetComponent) {
		this.currTargetComponent = currTargetComponent;
	}
	
	public Position getBlockedTargetPosition() {
		return blockedTargetPosition;
	}
	
	public List<Component> getTargetComponents() {
		if (targetComponents == null) {
			targetComponents = new ArrayList<>();
		}
		
		return targetComponents;
	}
	
	public boolean addTargetComponent(final Component targetComponent) {
		return getTargetComponents().add(targetComponent);
	}
	
	public boolean removeTargetComponent(final Component targetComponent) {
		return getTargetComponents().remove(targetComponent);
	}
	
	@Override
	public boolean isMobile() {
		return true;
	}

	@Override
	public boolean behave() {
		if (getTargetComponents().isEmpty()) {
			return false;
		}
		
		if (currTargetComponent == null || hasReachedCurrentTarget()) {
			currTargetComponent = nextTargetComponentToVisit();
			
			computePathToCurrentTargetComponent();
		}
		else if (currentPathPositionsIter == null) {
			// The path iterator is transient, so it is lost when the model is
			// serialized. A model read back from the persistence layer therefore
			// needs its path computed again before the robot can move, while the
			// target component it was heading to is kept.
			computePathToCurrentTargetComponent();
		}

		return moveToNextPathPosition() != 0;
	}
		
	private Component nextTargetComponentToVisit() {
		if (targetComponentsIterator == null || !targetComponentsIterator.hasNext()) {
			targetComponentsIterator = getTargetComponents().iterator();
		}
		
		return targetComponentsIterator.hasNext() ? targetComponentsIterator.next() : null;
	}
	
	private int moveToNextPathPosition() {
		final Motion motion = computeMotion();
		
		int displacement = motion == null ? 0 : getFactory().moveComponent(motion, this);

		if (displacement != 0) {
			notifyObservers();
		}
		else {
			if (motion != null) {
				// Another robot took the position between the check and the move
				blockedTargetPosition = motion.getTargetPosition();
			}

			if (isLivelyLocked()) {
				LOGGER.fine(getName() + " is lively locked at " + getPosition() + ".");

				final Position freeNeighbouringPosition = findFreeNeighbouringPosition();

				if (freeNeighbouringPosition != null) {
					displacement = getFactory().moveComponent(new Motion(getPosition(), freeNeighbouringPosition), this);

					if (displacement != 0) {
						LOGGER.fine(getName() + " stepped aside to " + freeNeighbouringPosition + " to remove the live lock.");

						blockedTargetPosition = null;
						computePathToCurrentTargetComponent();
						notifyObservers();
					}
				}
			}
		}

		return displacement;
	}

	private Position findFreeNeighbouringPosition() {
		final int step = getFactory().getPathResolution();
		final int[][] offsets;

		// Step perpendicular to the conflict first: stepping back along the same line
		// leaves the robot in the other robot's way and the livelock continues
		if (blockedTargetPosition.getxCoordinate() != getxCoordinate()) {
			offsets = new int[][] { {0, step}, {0, -step}, {step, 0}, {-step, 0} };
		}
		else {
			offsets = new int[][] { {step, 0}, {-step, 0}, {0, step}, {0, -step} };
		}

		for (final int[] offset : offsets) {
			final int x = getxCoordinate() + offset[0];
			final int y = getyCoordinate() + offset[1];

			if (x < 0 || y < 0 || x >= getFactory().getWidth() || y >= getFactory().getHeight()) {
				continue;
			}

			// Same shape sizes as the path finder (obstacles) and computeMotion() (robots)
			final PositionedShape cell = new RectangularShape(x, y, step, step);
			final PositionedShape robotSpot = new RectangularShape(x, y, 2, 2);

			if (!getFactory().hasObstacleAt(cell) && !getFactory().hasMobileComponentAt(robotSpot, this)) {
				return new Position(x, y);
			}
		}

		return null;
	}
	
	private void computePathToCurrentTargetComponent() {
		final List<Position> currentPathPositions = pathFinder.findPath(this, currTargetComponent);
		currentPathPositionsIter = currentPathPositions.iterator();
	}
	
	private Motion computeMotion() {
		// While waiting for a memorized blocked position, an exhausted path is not a
		// missing path: the robot must be able to retry that position once it is freed
		if (blockedTargetPosition == null && !currentPathPositionsIter.hasNext()) {

			// There is no free path to the target
			blocked = true;

			return null;
		}
		
		
		final Position targetPosition = getTargetPosition();
		final PositionedShape shape = new RectangularShape(targetPosition.getxCoordinate(),
														   targetPosition.getyCoordinate(),
				   										   2,
				   										   2);
		
		// If there is another robot, memorize the blocked target position for the next run
		if (getFactory().hasMobileComponentAt(shape, this)) {
			this.blockedTargetPosition = targetPosition;
			
			return null;
		}

		// Reset the memorized position
		this.blockedTargetPosition = null;
			
		return new Motion(getPosition(), targetPosition);
	}
	
	private Position getTargetPosition() {
		// If a target position was memorized, it means that the robot was blocked during the last iteration 
		// so it waited for another robot to pass. So try to move to this memorized position otherwise move to  
		// the next position from the path
		return this.blockedTargetPosition == null ? currentPathPositionsIter.next() : this.blockedTargetPosition;
	}
	
	@JsonIgnore
	public boolean isLivelyLocked() {
		final Position blockedTargetPosition = getBlockedTargetPosition();
		if (blockedTargetPosition == null) {
		return false;
		}
		final Component otherRobot =
		getFactory().getMobileComponentAt(blockedTargetPosition, this);
		return otherRobot != null &&
		getPosition().equals(((Robot) otherRobot).getBlockedTargetPosition());
		}
	

	private boolean hasReachedCurrentTarget() {
		return getPositionedShape().overlays(currTargetComponent.getPositionedShape());
	}
	
	@Override
	public boolean canBeOverlayed(final PositionedShape shape) {
		return true;
	}
	
	@Override
	public Style getStyle() {
		return blocked ? BLOCKED_STYLE : STYLE;
	}
}
