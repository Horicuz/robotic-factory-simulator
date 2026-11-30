# Robotic factory simulator

Simulator of a robotic factory, built over the four exercises of the course.
It can run on its own, or with its data and its simulation on servers.

## The two projects

| Project | What it is |
|---|---|
| `fr.tp.inf112.projects.robotsim` | this one: the model, the user interface and the servers it talks to |
| `fr.tp.slr201.projects.robotsim.service.simulation` | the simulation microservice |

## What each exercise added

| Exercise | What was done | Where |
|---|---|---|
| 1 | Livelock removed, one thread per component, collision-free moves | `model/Robot`, `model/Factory`, `model/Component` |
| 2 | Logging to the console and to an XML file; Hello World socket server; models stored on a persistence server | `config/logging.properties`, `net/` |
| 3 | Models turned into JSON text; simulation run by a Spring Boot microservice and polled over HTTP | `json/`, `app/RemoteSimulatorController`, the other project |
| 4 | Notification moved into notifier classes; the microservice publishes every change to Kafka and the window follows those events | `model/*Notifier`, `app/FactorySimulationEventConsumer`, `net/SimulationServiceUtils`, the other project |

## Running it

Five programs, started in this order.

| # | What | How | Console says |
|---|---|---|---|
| 1 | Zookeeper | in the Kafka folder: `bin/zookeeper-server-start.sh config/zookeeper.properties` | `binding to port 0.0.0.0/0.0.0.0:2181` |
| 2 | Kafka broker | in the Kafka folder: `bin/kafka-server-start.sh config/server.properties` | `[KafkaServer id=0] started` |
| 3 | Persistence server | `config/PersistenceServer.launch` | `Persistence server listening on port 2026` |
| 4 | Simulation microservice | `config/SimulationServiceApplication.launch` *(other project)* | `Tomcat started on port 8080` |
| 5 | Simulator | `config/SimulatorApplication.launch` | the factory window opens |

To start a launch configuration from the `config` folder: right-click it, then
**Run As**.

Then, in the factory window:

- **File > Save Canvas** asks for a name and stores the model on the
  persistence server, in `server-files`.
- **File > Open Canvas** lists the models the server holds and opens the
  chosen one.
- **Animation > Start Animation** has the microservice run the simulation,
  while the window only displays it. While it runs,
  <http://localhost:8080/simulation/factory.factory> (or the name it was saved
  under) shows the same model as JSON text, and the coordinates change at
  every refresh.
- **Animation > Stop Animation** stops it.

Save asks for a name only while the model has none, so save first, before
starting the animation. Starting the animation on a model that was never saved
stores it as `factory.factory`, since the microservice can only simulate a
model the persistence server holds.

Start carries on from what the window shows: after Stop the robots resume
where they stopped, and after Open they start from the positions just opened.
Starting never saves, so positions that were not saved are gone once a model
is opened again.

To watch the events themselves, in the Kafka folder:

    bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic simulation-topic-factory.factory

## Running the earlier exercises

The constants at the top of `SimulatorApplication` decide where the data and
the simulation live. Nothing else has to be changed.

| `USE_REMOTE_PERSISTENCE` | `USE_REMOTE_SIMULATION` | `USE_KAFKA_EVENTS` | What runs | Needs |
|---|---|---|---|---|
| `false` | `false` | — | exercise 1: the simulator alone | nothing |
| `true` | `false` | — | exercise 2: models on the persistence server | 3 |
| `true` | `true` | `false` | exercise 3: simulation on the microservice, polled | 3, 4 |
| `true` | `true` | `true` | exercise 4: simulation on the microservice, followed through Kafka *(the default)* | 1 to 5 |

To run the microservice without Kafka at all, also set `robotsim.kafka.enabled`
to `false` in its `application.properties`.

The Hello World server and client of exercise 2 have their own launch
configurations: `config/HelloWorldServer.launch`, then
`config/HelloWorldClient.launch`.

## How it is put together

The user interface is the `CanvasViewer` class of `libs/canvas-viewer.jar`. It
knows the rest of the program through two interfaces only, and that is what
makes the table above possible: each exercise adds an implementation rather
than changing what is already there.

    CanvasViewer
      |
      +-- CanvasPersistenceManager ....... where the models are stored
      |     FactoryPersistenceManager ......... a file of this computer
      |     RemoteFactoryPersistenceManager ... the persistence server, over a socket
      |
      +-- CanvasViewerController ......... who runs the simulation
            SimulatorController ............... this program
            RemoteSimulatorController ......... the simulation microservice, over HTTP

The factory model itself never changes between those cases. The robots, the
rooms and the path finding are the same objects, whether they live here or in
the microservice.

### The simulation

`Factory.startSimulation()` starts one thread per component, each one calling
`behave()` in a loop. Two robots heading for the same spot would otherwise keep
stepping into each other, so `Factory.moveComponent()` checks the target and
moves the component in one synchronized step, and a robot that finds itself
blocked by another one that is blocked by it steps aside.

In the distributed case these threads run inside the microservice.

### Telling the viewer that the model changed

The factory no longer notifies its observers itself: it hands that to a
`FactoryModelChangedNotifier`.

    FactoryModelChangedNotifier
      LocalFactoryModelChangedNotifier ...... calls the observers of this program
      KafkaFactoryModelChangeNotifier ....... publishes the model to Kafka (in the microservice)

When the simulation runs on the microservice, the viewer is in another
program, so `RemoteSimulatorController` gets fresh models for it in one of two
ways:

- **polling** (exercise 3): it asks the microservice for the model every
  hundred milliseconds;
- **Kafka events** (exercise 4): the microservice publishes the model to the
  topic `simulation-topic-<model name>` at every change, and
  `FactorySimulationEventConsumer` hands each one to the controller.

Either way the controller keeps the viewer in its own local notifier, so the
viewer stays registered while the models keep being replaced.

The models travel as JSON text, parsed by the mapper of
`FactoryModelObjectMapper`, which the microservice uses as well so that both
sides read the same text. `TestRobotSimSerializationJSON` checks a round trip
without starting anything else, and is much quicker to run than the whole
distributed simulator.

### Where the code departs from the statement

- The statement names the topic `simulation-<id>` on one page and
  `simulation-topic-<id>` on another. Both sides take the name from
  `SimulationServiceUtils.getTopicName()`, so they always agree.
- The consumer joins a group of its own and reads only the events published
  from now on, instead of the shared group reading from the earliest event.
  Otherwise a new run would first replay the events of the earlier runs, the
  last of which says that the simulation stopped, and would stop at once.
- A failed send is logged rather than thrown, since it happens on a Kafka
  thread where an exception would be lost.

## Logging

`config/logging.properties` sends the traces to the console as plain text and
to `config/robotsim0.log` as XML. The launch configurations point the
`java.util.logging.config.file` property at it. Lowering `.level` to `FINE`
shows the path finding and the robots stepping aside. The Kafka client library
only reports its warnings.

## Where things are

    src/fr/tp/inf112/projects/robotsim/
      app/        the application, the two controllers, the Kafka event consumer
      model/      the factory, its components, the notifiers, the path finding
      json/       the Jackson mapper shared with the microservice
      net/        the persistence server, the classes that call it, the Kafka settings
      test/       the serialization test
    config/       logging and launch configurations
    libs/         the libraries, exported so that the microservice sees them
    libs/kafka/   the Kafka client, not exported: the microservice has its own
