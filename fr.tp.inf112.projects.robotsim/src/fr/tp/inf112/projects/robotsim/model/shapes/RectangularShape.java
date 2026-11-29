package fr.tp.inf112.projects.robotsim.model.shapes;

import com.fasterxml.jackson.annotation.JsonProperty;

import fr.tp.inf112.projects.canvas.model.RectangleShape;

public class RectangularShape extends PositionedShape implements RectangleShape {
	
	private static final long serialVersionUID = -6113167952556242089L;

	private final int width;

	@JsonProperty("height")
	private final int heigth;

	/**
	 * Required by Jackson, which instantiates the shape before populating it.
	 */
	public RectangularShape() {
		this(0, 0, 0, 0);
	}

	public RectangularShape(final int xCoordinate,
							final int yCoordinate,
							final int width,
							final int height) {
		super(xCoordinate, yCoordinate);
	
		this.width = width;
		this.heigth = height;
	}

	@Override
	public int getWidth() {
		return width;
	}

	@Override
	public int getHeight() {
		return heigth;
	}

	@Override
	public String toString() {
		return super.toString() + " [width=" + width + ", height=" + heigth + "]";
	}
}
