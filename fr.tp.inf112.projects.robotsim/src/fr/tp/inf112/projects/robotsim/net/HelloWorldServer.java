package fr.tp.inf112.projects.robotsim.net;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A minimal server that reads one message from a client and answers it.
 *
 * The message is exchanged as a serialized object, so both sides use
 * {@link ObjectOutputStream} / {@link ObjectInputStream} over the socket.
 */
public class HelloWorldServer {

	private static final Logger LOGGER = Logger.getLogger(HelloWorldServer.class.getName());

	public static final int DEFAULT_PORT = 2025;

	private final int port;

	public HelloWorldServer(final int port) {
		this.port = port;
	}

	public int getPort() {
		return port;
	}

	/**
	 * Accepts clients one after the other until the process is killed.
	 */
	public void serve() throws IOException {
		// try-with-resources: the server socket is closed whatever happens
		try (final ServerSocket serverSocket = new ServerSocket(getPort())) {
			LOGGER.info("Hello world server listening on port " + getPort() + ".");

			while (true) {
				// accept() blocks until a client connects
				final Socket clientSocket = serverSocket.accept();

				LOGGER.info("Accepted a connection from " + clientSocket.getRemoteSocketAddress() + ".");

				handleClient(clientSocket);
			}
		}
	}

	private void handleClient(final Socket clientSocket) {
		// The output stream MUST be created before the input one. Creating an
		// ObjectInputStream blocks until it has read the header that the peer's
		// ObjectOutputStream writes, so if both sides opened their input stream
		// first, both would wait for each other forever.
		try (final Socket socket = clientSocket;
			 final ObjectOutputStream objectOutputStream = new ObjectOutputStream(socket.getOutputStream());
			 final ObjectInputStream objectInputStream = new ObjectInputStream(socket.getInputStream())) {

			final Object requestObject = objectInputStream.readObject();

			LOGGER.info("Received the message '" + requestObject + "'.");

			// The answer the exercise asks for
			final String responseMessage = "I received " + requestObject + "!";

			objectOutputStream.writeObject(responseMessage);
			objectOutputStream.flush();

			LOGGER.fine("Answered '" + responseMessage + "'.");
		}
		catch (final IOException | ClassNotFoundException ex) {
			// One faulty client must not bring the server down
			LOGGER.log(Level.WARNING, "Could not serve the client.", ex);
		}
	}

	public static void main(final String[] args) throws IOException {
		final int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;

		new HelloWorldServer(port).serve();
	}
}
