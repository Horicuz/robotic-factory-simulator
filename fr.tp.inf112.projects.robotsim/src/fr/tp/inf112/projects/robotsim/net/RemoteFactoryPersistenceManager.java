package fr.tp.inf112.projects.robotsim.net;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.logging.Logger;

import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.CanvasChooser;
import fr.tp.inf112.projects.canvas.model.impl.AbstractCanvasPersistenceManager;

/**
 * Persistence manager that stores the factory models on a {@link PersistenceServer}
 * instead of the local file system.
 *
 * The data is still serialized the same way, but the bytes go through a socket
 * and the server is the one writing them to a file.
 */
public class RemoteFactoryPersistenceManager extends AbstractCanvasPersistenceManager {

	private static final Logger LOGGER = Logger.getLogger(RemoteFactoryPersistenceManager.class.getName());

	public static final String DEFAULT_HOST = "localhost";

	private final String host;

	private final int port;

	public RemoteFactoryPersistenceManager(final CanvasChooser canvasChooser,
										   final String host,
										   final int port) {
		super(canvasChooser);

		this.host = host;
		this.port = port;
	}

	public RemoteFactoryPersistenceManager(final CanvasChooser canvasChooser) {
		this(canvasChooser, DEFAULT_HOST, PersistenceServer.DEFAULT_PORT);
	}

	public String getHost() {
		return host;
	}

	public int getPort() {
		return port;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public Canvas read(final String canvasId) throws IOException {
		LOGGER.info("Reading the factory model '" + canvasId + "' from the persistence server.");

		return (Canvas) request(canvasId);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void persist(final Canvas canvasModel) throws IOException {
		LOGGER.info("Persisting the factory model '" + canvasModel.getId() + "' on the persistence server.");

		request(canvasModel);
	}

	/**
	 * {@inheritDoc}
	 *
	 * The simulator user interface never deletes a model, so this is not
	 * supported by the remote persistence layer.
	 */
	@Override
	public boolean delete(final Canvas canvasModel) throws IOException {
		LOGGER.warning("Deleting a factory model is not supported by the remote persistence layer.");

		return false;
	}

	/**
	 * The names of the factory models held by the server, used by
	 * {@link RemoteFileCanvasChooser} to let the user pick one.
	 */
	public String[] listCanvasIds() throws IOException {
		return (String[]) request(PersistenceCommand.LIST);
	}

	/**
	 * Sends one request to the server and returns its answer. A new connection
	 * is opened for every request, which keeps the protocol stateless.
	 */
	private Object request(final Object requestObject) throws IOException {
		// The output stream is created first, as on the server side
		try (final Socket socket = new Socket(getHost(), getPort());
			 final ObjectOutputStream objectOutputStream = new ObjectOutputStream(socket.getOutputStream());
			 final ObjectInputStream objectInputStream = new ObjectInputStream(socket.getInputStream())) {

			objectOutputStream.writeObject(requestObject);
			objectOutputStream.flush();

			final Object responseObject = objectInputStream.readObject();

			// The server sends the exception back when it could not serve the request
			if (responseObject instanceof final Throwable throwable) {
				throw new IOException("The persistence server could not serve the request.", throwable);
			}

			return responseObject;
		}
		catch (final ClassNotFoundException ex) {
			throw new IOException(ex);
		}
	}
}
