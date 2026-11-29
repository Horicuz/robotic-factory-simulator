package fr.tp.slr201.projects.robotsim.service.simulation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the microservice that runs the simulation of the robotic
 * factory models on a server.
 */
@SpringBootApplication
public class SimulationServiceApplication {

	public static void main(final String[] args) {
		SpringApplication.run(SimulationServiceApplication.class, args);
	}
}
