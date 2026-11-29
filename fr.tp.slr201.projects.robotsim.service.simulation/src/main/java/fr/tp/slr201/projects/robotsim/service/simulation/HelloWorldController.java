package fr.tp.slr201.projects.robotsim.service.simulation;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The "Hello World!" service of the first part of the exercise, kept as the
 * simplest way to check that the server is up and answering.
 *
 * Open http://localhost:8080/hello in a browser, or /hello?name=Horia.
 */
@RestController
public class HelloWorldController {

	@GetMapping("/hello")
	public String sayHello(@RequestParam(value = "name", defaultValue = "World") final String name) {
		return "Hello " + name + "!";
	}
}
