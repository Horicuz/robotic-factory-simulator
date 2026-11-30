# Robotic factory simulation service

Runs the simulation of a robotic factory model on a server, so that the
simulator user interface only has to display it. Every change of the model is
also published to Kafka, which the simulator follows.

## What it talks to

    simulator (Swing)  --HTTP/JSON-->  this service  --socket-->  persistence server
         ^                                  |                     (exercise 2, port 2026)
         |                                  v
         +--------- events (JSON) ----  Kafka broker
                                        (exercise 4, port 9092)

## REST methods

| Method | What it does |
|---|---|
| `GET /hello` | the Hello World of the first part of exercise 3 |
| `GET /simulation/start/{canvasId}` | reads the model from the persistence server and starts simulating it, returns `true` on success |
| `GET /simulation/{canvasId}` | the model as it currently stands, as JSON |
| `GET /simulation/stop/{canvasId}` | stops the simulation, returns `true` |

All of them are GET so that they can be tried straight from a web browser.

`start` takes an optional `?resume=true`, which the simulator sends when it
still shows the model as it was stopped: the simulation then carries on from
there instead of reading the model again.

## Kafka events

While a model is simulated, `KafkaFactoryModelChangeNotifier` publishes the
whole model as JSON to the topic `simulation-topic-<model name>` every time it
changes. The topic is created when the simulation starts. The producer is
built in `SimulationServiceConfig`, so that it writes the JSON with the
simulator's own mapper.

## Running it

1. Start Zookeeper and the Kafka broker (see the simulator README).
2. Start the persistence server of the simulator project
   (`config/PersistenceServer.launch`).
3. Start `SimulationServiceApplication` from
   `config/SimulationServiceApplication.launch`.

   Run it from Eclipse rather than from the command line: the factory model
   classes come from the simulator project through the project reference
   described below, which Maven on its own knows nothing about.
4. Start the simulator.

`src/main/resources/application.properties` sets the port this service
listens on, where the persistence server is, and `robotsim.kafka.enabled`:
set it to `false` to run without Zookeeper and Kafka, as in exercise 3.

## How it is wired to the simulator project

The factory model classes come from the `fr.tp.inf112.projects.robotsim`
project, which is on the Java build path of this one as a project reference.
The libraries that project needs are marked as exported there, so that they
reach this service as well. The Kafka client is the exception: this service
gets it from Maven, through `spring-kafka`.

The Jackson object mapper is the one of the simulator, supplied as a Spring
bean in `SimulationServiceConfig`. Without it Spring would write the models
with a plain mapper, which does not record the concrete class of each
component, and the simulator could not parse them back.
