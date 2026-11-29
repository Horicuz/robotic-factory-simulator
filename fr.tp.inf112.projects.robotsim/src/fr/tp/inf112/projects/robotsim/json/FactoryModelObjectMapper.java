package fr.tp.inf112.projects.robotsim.json;

import java.util.ArrayList;
import java.util.LinkedHashSet;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.databind.jsontype.PolymorphicTypeValidator;

import fr.tp.inf112.projects.canvas.model.impl.BasicPoint;
import fr.tp.inf112.projects.graph.impl.BasicVertex;
import fr.tp.inf112.projects.robotsim.model.Component;
import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;

/**
 * Builds the Jackson object mapper used to exchange factory models as JSON text.
 *
 * The simulator, its serialization test and the simulation microservice must all
 * parse the very same text, so they share this single configuration rather than
 * each repeating it.
 */
public final class FactoryModelObjectMapper {

	private FactoryModelObjectMapper() {
	}

	/**
	 * The components of a factory are declared through abstract types, so the
	 * concrete class of every value has to be written next to it. Jackson only
	 * accepts to instantiate the classes that the validator below allows, which
	 * is what keeps an arbitrary class named in the text from being loaded.
	 */
	public static ObjectMapper newObjectMapper() {
		final PolymorphicTypeValidator typeValidator = BasicPolymorphicTypeValidator.builder()
				.allowIfSubType(PositionedShape.class.getPackageName())
				.allowIfSubType(Component.class.getPackageName())
				.allowIfSubType(BasicVertex.class.getPackageName())
				// The points of a polygon shape are BasicPoint instances
				.allowIfSubType(BasicPoint.class.getPackageName())
				.allowIfSubType(ArrayList.class.getName())
				.allowIfSubType(LinkedHashSet.class.getName())
				.build();

		final ObjectMapper objectMapper = new ObjectMapper();
		objectMapper.activateDefaultTyping(typeValidator, ObjectMapper.DefaultTyping.NON_FINAL);

		return objectMapper;
	}
}
