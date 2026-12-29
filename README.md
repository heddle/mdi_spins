# MDI Spins

Simulated Stern-Gerlach experiments with spin-1/2, spin-1 and SU(3) atoms, built on
[MDI](https://github.com/heddle/mdi) and [MDI 3D](https://github.com/heddle/mdi-3D).

![A lab in which a magnet turns the spin, with its fringe plot and Bloch sphere](docs/bench.png)

Build an experiment from analyzers, magnets and counters, send atoms through it
one at a time or by the thousand, and compare the counts with theory. Eleven
labs lead from splitting a beam to the three states of SU(3).

## For a class

A four-page primer takes students from installing Java to their first
interference experiment. It follows Experiments 1 to 4 in Chapter 1 of McIntyre's
*Quantum Mechanics*. The Word files are there to adapt for your own course.

- **For students**, with space for predictions and explanations:
  [PDF](https://github.com/heddle/mdi_spins/raw/main/docs/primer/MDI-Spins-Primer-Student.pdf) · [Word](https://github.com/heddle/mdi_spins/raw/main/docs/primer/MDI-Spins-Primer-Student.docx)
- **With the answers explained**: [PDF](https://github.com/heddle/mdi_spins/raw/main/docs/primer/MDI-Spins-Primer.pdf) · [Word](https://github.com/heddle/mdi_spins/raw/main/docs/primer/MDI-Spins-Primer.docx)

## Run the prebuilt download

[Download the latest runnable ZIP](https://github.com/heddle/mdi_spins/releases/latest/download/mdi_spins-runnable.zip) · [Release notes](https://github.com/heddle/mdi_spins/releases/latest).

With Java 17 or newer installed, extract the entire ZIP, open a terminal in the
extracted folder, and run:

```bash
java -jar mdi_spins.jar
```

Keep the bundled `lib` folder next to the JAR. No Maven build is required.

Before publication, the release workflow smoke-tests the runnable ZIP on Linux,
Windows, Intel macOS, and Apple Silicon macOS with Java 17, launching it without
Maven.

## Build from source

You need Java 17 or later and Maven.

```bash
mvn compile exec:java
```

## Labs

Pick one from the **Labs** menu. Its notes appear under the bench. Opening a lab
replaces the experiment on the bench, and one undo brings the old one back.

**File > Save Experiment** and **Open Experiment** keep your own as JSON. To
write a lab, save an experiment and fill in these fields in a text editor:

| Field | Meaning |
| --- | --- |
| `title` | Shown above the notes |
| `notes` | What to do |
| `hideTheory` | `true` opens it with the predictions hidden |

Settings that a device does not mention have their usual values. A file with a
mistake is refused with the reason. The counts are not saved.

The app does not ask about unsaved experiments when you quit.

## Use the bench

- Click a device in the palette, then click the bench to put it there. Drag it
  to move it.
- Click **Connect** in the palette to wire devices: click an output, then the
  device it feeds, or drag between them. Outputs are marked, solid if free, and
  devices stay put. Click anywhere on a device to use its first free output.
  Press Esc when done.
- With the pointer, dragging from an output also connects.
- An output holds one wire, and a new one replaces it. Several wires may enter
  one device.
- To insert a new device, pick it from the palette and click a wire. The wire
  leads into it, and its first output leads on. Devices move apart if there is
  no room.
- An output with no wire ends in a **beam stop**, a small dark bar with the share
  of the atoms that end there and the theory in brackets. The final counters and
  the stops add up to 100%. The numbers go where there is room. If there is
  none, three dots take their place: point at them to read the numbers.
- A counter can go anywhere. Connect its output and it counts atoms and passes
  them on.
- Select a device to change its settings in the panel. Double-click an analyzer
  or magnet to step its direction through X, Y and Z, or through the matrices of
  SU(3).
- Select a device or wire and press Delete to remove it. The gun always stays.
- Set the gun to **User state** to type the state vector yourself. Amplitudes can
  be written as `-i`, `0.5+0.5i`, `sqrt(3)/2` or `exp(i pi/3)`, and are normalized
  for you. For spin 1/2 and spin 1 they can be along X, Y or Z.
- Send 1 to 10,000 atoms at a time, or press Go to keep them coming. A counter
  shows how many have reached it and a bar for their share of the atoms, with its
  standard error. The orange line is the theory.
- Counts start again from zero when the experiment changes, but not when a
  device is only moved.
- Turn off **Show theory** to work out an unknown state from the counts alone.
- Watch an analyzer to see which output each atom takes. Its beams then no
  longer interfere.
- **Fringe plot** draws the share of atoms at a counter against the angle of a
  magnet. **Measure** sends atoms at every 20 degrees.
- **Bloch sphere** shows the spin of the atoms at the selected device or wire
  (below).
- Click the **i** button on any view for a page about how to use it, how to read it
  and the physics behind it.
- To save or copy a picture of any view, right-click it and choose **Save Image**.
  On the bench, right-click an empty place.
- Undo and redo with the buttons or Cmd/Ctrl+Z and Cmd/Ctrl+Shift+Z.

The predictions follow every change. If beams meet that cannot be joined, the
predictions go blank and the panel says where.

The panel gives chi-squared for all the counts together, once at least 5 atoms
are expected at every place an atom can end. Counts made on the way are left out,
so that no atom is used twice. The p-value is how often a
correct theory would do at least this badly.

## The Bloch sphere

For spin 1/2, the blue arrow is the spin of the atoms in the selected wire, or
entering the selected analyzer or counter. It reaches the surface if every atom
is in the same state, and is shorter if the states are mixed. Unpolarized atoms
have no arrow, only a dot.

- Select a magnet to see the spin before (pale) and after, with the magnet's axis
  and the path of the turn in red.
- Select an analyzer to see its axis in red and how it will split the atoms.
- Tick **Keep showing this** to watch one device while you change another. In lab
  7, keep Analyzer 2 on show and turn the magnet.
- Drag to look from another side.

It is part of the theory, so it is empty while **Show theory** is off. It needs
OpenGL, which takes a few seconds to start the first time. Everything else works
without it.

## The physics

`edu.cnu.mdi.spins.model` has no Swing. An `Experiment` is a set of devices and
the connections between them, and `Engine.solve` works out exactly where the
atoms go.

- **Directions** are polar angles in radians. Spin-1 states are listed in the
  order +1, 0, -1.
- **Basis states** along X and Y have the usual textbook phases: their first
  component along Z that is not zero is positive. This matters only for a user
  state.
- **A magnet** turns the spin by its angle about its direction, the same angle
  for spin 1/2 and spin 1. In the original SPINS one step of the magnet setting
  is 10 degrees for spin 1/2 and 5 degrees for spin 1.
- **SU(3) atoms** have three states and no direction in space. An analyzer or
  magnet is set to one of the eight Gell-Mann matrices instead. An analyzer sends
  the value +1 up, 0 to the middle and -1 down. λ8 has only two values, so its
  middle output stays empty, and states 1 and 2 leave together by the upper one.
  A magnet turns the state by its angle about half the matrix, the usual SU(3)
  convention, so one step of the original is 10 degrees.
- **Sz** is the spin-1 z matrix, about which a magnet turns by the whole matrix.
  The original SPINS uses it as its SU(3) number 8 in place of λ8.
- **Unwatched beams** joined at the input of a device interfere. A **watched**
  analyzer records which way each atom went, so its beams do not.
- **Joining beams** at an analyzer or magnet is allowed only if their spin
  states are orthogonal whatever the initial state. No lossless device can merge
  them otherwise, and the engine reports an error. The outputs of one analyzer
  qualify, also with magnets along the analyzer's own axis in the arms.
  A counter with nothing after it accepts any beams.
- **A counter on the way** is ideal: it records each atom and leaves its spin
  alone. Most real detectors would absorb the atom or disturb it. On a single
  path it changes nothing, but in one arm of an interferometer it tells which way
  each atom went, so the fringes disappear.
- **The Bloch arrow** is the average of the Pauli matrices over the atoms in a
  beam. `Engine.spins` gives it for every input and output.
- **Outputs that are not connected** are exits. The probabilities of the exits and
  of the counters where atoms stop always add up to 1. In χ² each of them is a
  result of its own, and χ² appears once every possible one expects 5 atoms.

## How it is put together

| Package | Contents |
| --- | --- |
| `edu.cnu.mdi.spins.model` | Experiments and the engine. No Swing. |
| `edu.cnu.mdi.spins.sim` | Counting atoms, and scanning a magnet's angle. No Swing. |
| `edu.cnu.mdi.spins.view` | The bench, its devices and wires, the fringe plot, the Bloch sphere, saved experiments and labs. |

The labs are saved experiments in `src/main/resources/labs`. A test checks that
each gives the shares its notes promise.

The devices and wires on the bench are the only record of the experiment, which
is worked out from them after every change.

## Test

```bash
mvn verify
```

The desktop check needs a display. It builds an interferometer with mouse events
and saves screenshots in `target/`:

```bash
mvn test-compile exec:java -Dexec.mainClass=edu.cnu.mdi.spins.view.DesktopSmoke -Dexec.classpathScope=test
```

## Release

Set the version in `pom.xml` and push a matching tag, such as `v0.1.0`. The
**Publish release** workflow builds the ZIP, checks it on all four desktops and
then publishes it. Running the workflow by hand without a tag rehearses all of
that except publishing.

## Credits and license

Based on SPINS, copyright 2002 David H. McIntyre, Oregon State University,
written by Lichun Jia and David H. McIntyre after the original Macintosh program
by Daniel V. Schroeder (*Am. J. Phys.* **61**, 798 (1993)).

Copyright 2026 David Heddle. MDI Spins is free software under the GNU General
Public License, version 3 or (at your option) any later version. See
[LICENSE](LICENSE).
