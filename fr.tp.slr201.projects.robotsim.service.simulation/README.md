# Robotic factory simulation service

Runs the simulation of a robotic factory model on a server, so that the
simulator user interface only has to display it.

## What it talks to

    simulator (Swing)  --HTTP/JSON-->  this service  --socket-->  persistence server
                                                                  (exercise 2, port 2026)

## REST methods

| Method | What it does |
|---|---|
| `GET /hello` | the Hello World of the first part of the exercise |
| `GET /simulation/start/{canvasId}` | reads the model from the persistence server and starts simulating it, returns `true` on success |
| `GET /simulation/{canvasId}` | the model as it currently stands, as JSON |
| `GET /simulation/stop/{canvasId}` | stops the simulation, returns `true` |

All of them are GET so that they can be tried straight from a web browser.

## Running it

1. Start the persistence server of the simulator project (`config/PersistenceServer.launch`).
2. Save a factory model on it from the simulator, for instance under the name
   `factory`, which the simulator then asks this service to simulate.
3. Start `SimulationServiceApplication` from `config/SimulationServiceApplication.launch`.

   Run it from Eclipse rather than from the command line: the factory model
   classes come from the simulator project through the project reference
   described below, which Maven on its own knows nothing about.
4. Start the simulator.

The host and the port of the persistence server, and the port this service
listens on, are set in `src/main/resources/application.properties`.

## How it is wired to the simulator project

The factory model classes come from the `fr.tp.inf112.projects.robotsim`
project, which is on the Java build path of this one as a project reference.
The libraries that project needs are marked as exported there, so that they
reach this service as well.

The Jackson object mapper is the one of the simulator, supplied as a Spring
bean in `SimulationServiceConfig`. Without it Spring would write the models
with a plain mapper, which does not record the concrete class of each
component, and the simulator could not parse them back.
