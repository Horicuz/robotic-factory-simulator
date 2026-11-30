# Robotic factory simulator

Simulator of a robotic factory, built over the four exercises of the course.
It can run on its own, or with its data and its simulation on servers.

## The two projects

| Project | What it is |
|---|---|
| `fr.tp.inf112.projects.robotsim` | this one: the model, the user interface and the servers it talks to |
| `fr.tp.slr201.projects.robotsim.service.simulation` | the simulation microservice |

## Running it

Three programs, started in this order. Each one has a launch configuration in
the `config` folder: right-click it, then **Run As**.

| # | Launch configuration | Waits for | Console says |
|---|---|---|---|
| 1 | `config/PersistenceServer.launch` | port 2026 | `Persistence server listening on port 2026` |
| 2 | `SimulationServiceApplication.launch` *(other project)* | port 8080 | `Tomcat started on port 8080` |
| 3 | `config/SimulatorApplication.launch` | — | the factory window opens |

Then, in the factory window:

- **File > Save Canvas** asks for a name and stores the model on the
  persistence server, in `server-files`.
- **File > Open Canvas** lists the models the server holds and opens the
  chosen one.
- **Animation > Start Animation** has the microservice run the simulation,
  while the window only displays it. While it runs,
  <http://localhost:8080/simulation/demo.factory> shows the same model as JSON
  text, and the coordinates change at every refresh.
- **Animation > Stop Animation** stops it.

Save asks for a name only while the model has none, so save first, before
starting the animation. Starting the animation on a model that was never saved
stores it as `factory.factory`, since the microservice can only simulate a
model the persistence server holds.

## Running it without the servers

The two constants at the top of `SimulatorApplication` decide where the data
and the simulation live. Nothing else has to be changed.

| `USE_REMOTE_PERSISTENCE` | `USE_REMOTE_SIMULATION` | What runs |
|---|---|---|
| `false` | `false` | the simulator alone, no server at all |
| `true` | `false` | models stored on the persistence server, simulation in the window |
| `true` | `true` | models stored on the server, simulation on the microservice *(the default)* |

With both set to `false` the program needs nothing else running, which is the
quickest way to tell a problem of the model apart from a problem of the
distribution.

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

### Reaching the viewer from another machine

The viewer learns about changes by observing the model, which only works while
both are in the same program. Once the simulation runs on the microservice,
`RemoteSimulatorController` reads a fresh model every hundred milliseconds and
moves the observers of the previous model onto it, which is what makes the
display follow.

The models travel as JSON text, parsed by the mapper of
`FactoryModelObjectMapper`, which the microservice uses as well so that both
sides read the same text. `TestRobotSimSerializationJSON` checks a round trip
without starting anything else, and is much quicker to run than the whole
distributed simulator.

## Logging

`config/logging.properties` sends the traces to the console as plain text and
to `config/robotsim0.log` as XML. The launch configurations point the
`java.util.logging.config.file` property at it. Lowering `.level` to `FINE`
shows the path finding and the robots stepping aside.

## Where things are

    src/fr/tp/inf112/projects/robotsim/
      app/        the application, the two controllers
      model/      the factory, its components, the path finding
      json/       the Jackson mapper shared with the microservice
      net/        the persistence server and the classes that call it
      test/       the serialization test
    config/       logging and launch configurations
    libs/         the libraries, exported so that the microservice sees them
