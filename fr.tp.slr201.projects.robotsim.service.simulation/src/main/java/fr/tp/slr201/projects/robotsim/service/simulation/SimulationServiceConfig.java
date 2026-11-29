package fr.tp.slr201.projects.robotsim.service.simulation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.robotsim.json.FactoryModelObjectMapper;
import fr.tp.inf112.projects.robotsim.net.RemoteFactoryPersistenceManager;

/**
 * Supplies the beans the simulation service needs.
 */
@Configuration
public class SimulationServiceConfig {

	/**
	 * Spring would otherwise serialize the factory models with a plain mapper,
	 * which does not write the concrete class of the components and therefore
	 * produces text the simulator cannot parse back. This replaces it with the
	 * very mapper the simulator uses.
	 */
	@Bean
	@Primary
	public ObjectMapper objectMapper() {
		return FactoryModelObjectMapper.newObjectMapper();
	}

	/**
	 * Reads the factory models from the persistence server of the previous
	 * exercise. No model chooser is needed, as the service never asks a user
	 * which model to open: the simulator passes the identifier.
	 */
	@Bean
	public RemoteFactoryPersistenceManager persistenceManager(
			@Value("${robotsim.persistence.host}") final String host,
			@Value("${robotsim.persistence.port}") final int port) {
		return new RemoteFactoryPersistenceManager(null, host, port);
	}
}
