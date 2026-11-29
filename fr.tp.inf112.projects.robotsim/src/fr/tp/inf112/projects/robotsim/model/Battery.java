package fr.tp.inf112.projects.robotsim.model;

import java.io.Serializable;

public class Battery implements Serializable {
	
	private static final long serialVersionUID = 5744149485828674046L;

	private final float capacity;
	
	private float level;

	/**
	 * Required by Jackson, which instantiates the battery before populating it.
	 */
	public Battery() {
		this(0.0f);
	}

	public Battery(final float capacity) {
		this.capacity = capacity;
		level = capacity;
	}

	public float getCapacity() {
		return capacity;
	}

	public float getLevel() {
		return level;
	}

	public void setLevel(final float level) {
		this.level = level;
	}
	
	public float consume(float energy) {
		level-= energy;
		
		return level;
	}
	
	public float charge(float energy) {
		level+= energy;
		
		return level;
	}

	@Override
	public String toString() {
		return "Battery [capacity=" + capacity + "]";
	}
}
