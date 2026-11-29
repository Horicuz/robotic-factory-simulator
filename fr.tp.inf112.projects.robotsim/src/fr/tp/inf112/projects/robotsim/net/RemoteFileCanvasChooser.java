package fr.tp.inf112.projects.robotsim.net;

import java.io.IOException;
import java.util.logging.Logger;

import javax.swing.JOptionPane;

import fr.tp.inf112.projects.canvas.view.FileCanvasChooser;

/**
 * Lets the user choose a factory model among those held by the
 * {@link PersistenceServer}.
 *
 * The inherited {@link FileCanvasChooser} opens a file dialog on the local file
 * system, which is of no use once the models live on another machine, so the
 * browsing itself is redefined.
 */
public class RemoteFileCanvasChooser extends FileCanvasChooser {

	private static final Logger LOGGER = Logger.getLogger(RemoteFileCanvasChooser.class.getName());

	/**
	 * Used to ask the server which models it holds. It is set after construction
	 * because the persistence manager needs the chooser in its own constructor.
	 */
	private RemoteFactoryPersistenceManager persistenceManager;

	public RemoteFileCanvasChooser(final String fileExtension, final String fileTypeDescription) {
		super(fileExtension, fileTypeDescription);
	}

	public RemoteFactoryPersistenceManager getPersistenceManager() {
		return persistenceManager;
	}

	public void setPersistenceManager(final RemoteFactoryPersistenceManager persistenceManager) {
		this.persistenceManager = persistenceManager;
	}

	/**
	 * {@inheritDoc}
	 *
	 * When <code>open</code> is true the models available on the server are
	 * offered in a combo box. Otherwise the user is only asked for a name under
	 * which the current model should be saved.
	 */
	@Override
	protected String browseCanvases(final boolean open) throws IOException {
		return open ? chooseExistingCanvas() : askForNewCanvasId();
	}

	private String chooseExistingCanvas() throws IOException {
		final String[] canvasIds = getPersistenceManager().listCanvasIds();

		LOGGER.fine("The persistence server holds " + canvasIds.length + " factory model(s).");

		if (canvasIds.length == 0) {
			JOptionPane.showMessageDialog(getViewer(),
										  "The persistence server holds no factory model yet.",
										  "Open a Factory Model",
										  JOptionPane.INFORMATION_MESSAGE);

			return null;
		}

		// Passing the names as selectionValues turns the dialog into a combo box
		return (String) JOptionPane.showInputDialog(getViewer(),
													"Select the factory model to open.",
													"Open a Factory Model",
													JOptionPane.QUESTION_MESSAGE,
													null,
													canvasIds,
													canvasIds[0]);
	}

	private String askForNewCanvasId() {
		// A single text field. The inherited newCanvasId() appends the file
		// extension if it is missing, so the plain name is returned here
		return JOptionPane.showInputDialog(getViewer(),
										   "Enter the name under which the factory model should be saved.",
										   "Save the Factory Model",
										   JOptionPane.QUESTION_MESSAGE);
	}
}
