package fr.tp.inf112.projects.robotsim.model;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import fr.tp.inf112.projects.canvas.controller.Observer;

/**
 * Notifies the observers that live in the same program as the model, such as
 * the viewer displaying it. This is what the factory did before the
 * notification was moved out of it.
 */
public class LocalFactoryModelChangedNotifier implements FactoryModelChangedNotifier {

	// The components call notifyObservers() from their own threads while the
	// viewer registers itself from the user interface thread. A copy on write
	// list lets the former go through the observers while the latter changes
	// them, where a plain list would throw a ConcurrentModificationException.
	private final List<Observer> observers = new CopyOnWriteArrayList<>();

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void notifyObservers() {
		for (final Observer observer : observers) {
			observer.modelChanged();
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public boolean addObserver(final Observer observer) {
		return observers.add(observer);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public boolean removeObserver(final Observer observer) {
		return observers.remove(observer);
	}
}
