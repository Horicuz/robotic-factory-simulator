package fr.tp.inf112.projects.robotsim.net;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.logging.Logger;

/**
 * A minimal client that sends one message to {@link HelloWorldServer} and logs
 * the answer it gets back.
 */
public class HelloWorldClient {

	private static final Logger LOGGER = Logger.getLogger(HelloWorldClient.class.getName());

	public static final String DEFAULT_HOST = "localhost";

	private final String host;

	private final int port;

	public HelloWorldClient(final String host, final int port) {
		this.host = host;
		this.port = port;
	}

	public String getHost() {
		return host;
	}

	public int getPort() {
		return port;
	}

	/**
	 * Sends the given message and returns the server's answer.
	 */
	public Object sendMessage(final Object message) throws IOException, ClassNotFoundException {
		// Same ordering constraint as on the server side: output stream first
		try (final Socket socket = new Socket(getHost(), getPort());
			 final ObjectOutputStream objectOutputStream = new ObjectOutputStream(socket.getOutputStream());
			 final ObjectInputStream objectInputStream = new ObjectInputStream(socket.getInputStream())) {

			LOGGER.info("Connected to " + getHost() + ":" + getPort() + ".");

			objectOutputStream.writeObject(message);
			objectOutputStream.flush();

			LOGGER.info("Sent the message '" + message + "'.");

			final Object responseObject = objectInputStream.readObject();

			LOGGER.info("The server answered '" + responseObject + "'.");

			return responseObject;
		}
	}

	public static void main(final String[] args) throws IOException, ClassNotFoundException {
		final String host = args.length > 0 ? args[0] : DEFAULT_HOST;
		final int port = args.length > 1 ? Integer.parseInt(args[1]) : HelloWorldServer.DEFAULT_PORT;

		new HelloWorldClient(host, port).sendMessage("my message");
	}
}
