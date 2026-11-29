package fr.tp.inf112.projects.robotsim.net;

import java.io.Serializable;

/**
 * Requests sent to the {@link PersistenceServer} that are neither a factory
 * model to persist nor the identifier of a model to read.
 *
 * Enumerations are serializable, so a constant can be sent over the socket
 * just like any other object, and the server tells it apart from a String or a
 * Factory by its type.
 */
public enum PersistenceCommand implements Serializable {

	/**
	 * Asks the server for the names of the factory model files it holds.
	 * The server answers with a String array.
	 */
	LIST;
}
