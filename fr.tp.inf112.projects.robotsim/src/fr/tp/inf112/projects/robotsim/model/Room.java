package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.List;

import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

public class Room extends Component {
	
	private static final long serialVersionUID = 1449569724908316962L;

	public static enum WALL {LEFT, TOP, RIGHT, BOTTOM};
	
	private static final int WALL_THICKNESS = 5;
	
	// The walls are placed along the border of the room, so they are recomputed
	// from its shape rather than transferred with the model
	private PositionedShape leftWall;

	private PositionedShape rightWall;

	private PositionedShape topWall;

	private PositionedShape bottomWall;
	
	private final List<Area> areas;

	private final List<Door> doors;

	/**
	 * Required by Jackson, which instantiates the room before populating it.
	 */
	public Room() {
		this(null, null, null);
	}

	public Room(final Factory factory,
				final RectangularShape shape,
				final String name) {
		super(factory, shape, name);

		areas = new ArrayList<>();
		doors = new ArrayList<>();
	}

	private PositionedShape getLeftWall() {
		if (leftWall == null) {
			leftWall = new RectangularShape(getxCoordinate(), getyCoordinate(), WALL_THICKNESS, getHeight() + WALL_THICKNESS);
		}

		return leftWall;
	}

	private PositionedShape getRightWall() {
		if (rightWall == null) {
			rightWall = new RectangularShape(getxCoordinate() + getWidth(), getyCoordinate(), WALL_THICKNESS, getHeight() + WALL_THICKNESS);
		}

		return rightWall;
	}

	private PositionedShape getTopWall() {
		if (topWall == null) {
			topWall = new RectangularShape(getxCoordinate(), getyCoordinate(), getWidth(), WALL_THICKNESS);
		}

		return topWall;
	}

	private PositionedShape getBottomWall() {
		if (bottomWall == null) {
			bottomWall = new RectangularShape(getxCoordinate(), getyCoordinate() + getHeight(), getWidth(), WALL_THICKNESS);
		}

		return bottomWall;
	}
	
	protected boolean addArea(final Area area) {
		return areas.add(area);
	}
	
	protected boolean addDoor(final Door door) {
		return doors.add(door);
	}
	
	public List<Area> getAreas() {
		return areas;
	}

	public List<Door> getDoors() {
		return doors;
	}

	@Override
	public boolean overlays(final PositionedShape shape) {
		return getLeftWall().overlays(shape) || getRightWall().overlays(shape) ||
			   getTopWall().overlays(shape) || getBottomWall().overlays(shape);
	}

	@Override
	public boolean canBeOverlayed(final PositionedShape shape) {
		final Door overlayedDoor = getOverlayedDoor(shape);
		
		if (overlayedDoor != null) {
			return overlayedDoor.canBeOverlayed(shape);
		}
		
		if (getLeftWall().overlays(shape) || getRightWall().overlays(shape) ||
			getTopWall().overlays(shape) || getBottomWall().overlays(shape)) {
			return false;
		}
		
		return true;
	}
	
	private Door getOverlayedDoor(final PositionedShape shape) {
		for (final Door door : getDoors()) {
			if (door.overlays(shape)) {
				return door;
			}
		}
		
		return null;
	}

	@Override
	public String toString() {
		return super.toString() + " areas=" + areas + "]";
	}
}
