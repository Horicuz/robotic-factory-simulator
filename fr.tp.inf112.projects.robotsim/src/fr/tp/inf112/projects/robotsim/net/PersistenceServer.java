package fr.tp.inf112.projects.robotsim.net;

import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryPersistenceManager;

/**
 * Stores factory models on behalf of remote simulators.
 *
 * The protocol is deliberately minimal: the server deserializes whatever the
 * client sent and decides what to do from its type.
 * <ul>
 * <li>a String is the identifier of a model to read, and the model is sent back;</li>
 * <li>a {@link Factory} is a model to persist, and a Boolean is sent back;</li>
 * <li>{@link PersistenceCommand#LIST} asks for the names of the stored models,
 *     and a String array is sent back.</li>
 * </ul>
 * When the request fails, the exception itself is sent back so that the client
 * can report the real cause.
 */
public class PersistenceServer {

	private static final Logger LOGGER = Logger.getLogger(PersistenceServer.class.getName());

	public static final int DEFAULT_PORT = 2026;

	public static final String DEFAULT_DIRECTORY = "server-files";

	private final int port;

	/**
	 * Where the models are stored. It stands for the file system of the server,
	 * kept apart from the client's own files so that it is visible that the
	 * models really travel over the network.
	 */
	private final File directory;

	/**
	 * The persistence manager given with the project is reused as is: it already
	 * knows how to serialize a model to a file and read it back.
	 */
	private final FactoryPersistenceManager persistenceManager;

	public PersistenceServer(final int port, final String directoryName) {
		this.port = port;
		this.directory = new File(directoryName);

		// The server has no user interface, so it never needs a canvas chooser
		this.persistenceManager = new FactoryPersistenceManager(null);
	}

	public int getPort() {
		return port;
	}

	public File getDirectory() {
		return directory;
	}

	public void serve() throws IOException {
		if (!getDirectory().isDirectory() && !getDirectory().mkdirs()) {
			throw new IOException("Could not create the server directory '" + getDirectory() + "'.");
		}

		try (final ServerSocket serverSocket = new ServerSocket(getPort())) {
			LOGGER.info("Persistence server listening on port " + getPort()
						+ ", storing the models in '" + getDirectory().getAbsolutePath() + "'.");

			while (true) {
				handleClient(serverSocket.accept());
			}
		}
	}

	private void handleClient(final Socket clientSocket) {
		// As for the hello world server, the output stream must be created
		// before the input one to avoid both peers blocking on each other
		try (final Socket socket = clientSocket;
			 final ObjectOutputStream objectOutputStream = new ObjectOutputStream(socket.getOutputStream());
			 final ObjectInputStream objectInputStream = new ObjectInputStream(socket.getInputStream())) {

			final Object request = objectInputStream.readObject();

			LOGGER.fine("Received a request of type " + request.getClass().getSimpleName() + ".");

			final Object response = processRequest(request);

			objectOutputStream.writeObject(response);
			objectOutputStream.flush();
		}
		catch (final IOException | ClassNotFoundException ex) {
			// One faulty client must not bring the server down
			LOGGER.log(Level.WARNING, "Could not serve the client.", ex);
		}
	}

	/**
	 * Dispatches on the type of the received object, as described in the class
	 * comment. The returned object is what gets sent back to the client.
	 */
	private Object processRequest(final Object request) {
		try {
			if (request instanceof final Factory factoryModel) {
				return persistFactory(factoryModel);
			}

			if (request instanceof final String canvasId) {
				return readFactory(canvasId);
			}

			if (request == PersistenceCommand.LIST) {
				return listCanvasIds();
			}

			return new IOException("Unsupported request '" + request + "'.");
		}
		catch (final IOException ex) {
			LOGGER.log(Level.WARNING, "Could not process the request.", ex);

			// The exception travels back so that the client reports the real cause
			return ex;
		}
	}

	private Boolean persistFactory(final Factory factoryModel) throws IOException {
		final String canvasId = fileName(factoryModel.getId());

		// The persistence manager uses the model id as the file path, so point it
		// into the server directory for the time of the write
		factoryModel.setId(new File(getDirectory(), canvasId).getPath());

		persistenceManager.persist(factoryModel);

		LOGGER.info("Persisted the factory model '" + canvasId + "'.");

		return Boolean.TRUE;
	}

	private Canvas readFactory(final String canvasId) throws IOException {
		final String fileName = fileName(canvasId);
		final Canvas canvasModel = persistenceManager.read(new File(getDirectory(), fileName).getPath());

		// The stored id is the server side path. The client must see a plain file
		// name, otherwise the server directory would pile up on every save
		canvasModel.setId(fileName);

		LOGGER.info("Read the factory model '" + fileName + "'.");

		return canvasModel;
	}

	private String[] listCanvasIds() {
		// Only the files directly in the server directory, no subdirectories
		final String[] canvasIds = getDirectory().list((dir, name) -> new File(dir, name).isFile());

		LOGGER.info("Listed " + (canvasIds == null ? 0 : canvasIds.length) + " factory model(s).");

		return canvasIds == null ? new String[0] : canvasIds;
	}

	/**
	 * Keeps only the file name of an identifier, so that a client cannot reach
	 * outside the server directory.
	 */
	private String fileName(final String canvasId) {
		return new File(canvasId).getName();
	}

	public static void main(final String[] args) throws IOException {
		final int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
		final String directoryName = args.length > 1 ? args[1] : DEFAULT_DIRECTORY;

		new PersistenceServer(port, directoryName).serve();
	}
}
