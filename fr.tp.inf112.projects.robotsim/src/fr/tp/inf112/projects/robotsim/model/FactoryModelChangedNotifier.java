package fr.tp.inf112.projects.robotsim.model;

import fr.tp.inf112.projects.canvas.controller.Observer;

/**
 * Tells the observers of a factory model that its data has changed.
 *
 * The factory used to do this itself, on top of holding its data. Taking it
 * out leaves the factory with a single responsibility, and lets the way the
 * observers are reached change without touching the model: directly when the
 * user interface runs in the same program, through a message broker when the
 * model is simulated somewhere else.
 */
public interface FactoryModelChangedNotifier {

	void notifyObservers();

	boolean addObserver(Observer observer);

	boolean removeObserver(Observer observer);
}
