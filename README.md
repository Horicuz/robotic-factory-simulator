# Robotic factory simulator

Course project of CSC_4SL01_TP: a robotic factory simulator, whose simulation
is then moved to a microservice that publishes its events to Kafka.

| Folder | Eclipse project |
|---|---|
| [`fr.tp.inf112.projects.robotsim`](fr.tp.inf112.projects.robotsim) | the simulator client: model, user interface, persistence server |
| [`fr.tp.slr201.projects.robotsim.service.simulation`](fr.tp.slr201.projects.robotsim.service.simulation) | the simulation microservice (Spring Boot) |

## Opening it in Eclipse

**File > Import > General > Existing Projects into Workspace**, then select the
folder of this repository: both projects are found. Import them together, since
the microservice uses the model classes of the simulator project. Then
right-click the microservice project, **Maven > Update Project**.

The [simulator README](fr.tp.inf112.projects.robotsim/README.md) says what each
exercise added and how to run each of them. The history follows the exercises,
Lab 1 to Lab 4.
