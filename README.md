# MDI Spins

Simulated Stern-Gerlach experiments with spin-1/2 and spin-1 atoms, built on
[MDI](https://github.com/heddle/mdi).

![An interferometer with a magnet in one arm, and its fringes](docs/bench.png)

**Status:** you can build experiments, send atoms, and compare the counts with
theory. Saving experiments and a set of ready-made ones are still to come.

## Run it

You need Java 17 or later and Maven.

```bash
mvn compile exec:java
```

## Use the bench

- Click a device in the palette, then click the bench to put it there. Drag it
  to move it.
- Drag from an output to another device to connect them. An output holds one
  wire, and a new one replaces it. Several wires may enter one device.
- Select a device to change its settings in the panel. Double-click an analyzer
  or magnet to step its direction through X, Y and Z.
- Select a device or wire and press Delete to remove it. The gun always stays.
- Send 1 to 10,000 atoms at a time, or press Go to keep them coming. A counter
  shows how many it has caught and a bar for their share of the atoms, with its
  standard error. The orange line is the theory.
- Counts start again from zero when the experiment changes, but not when a
  device is only moved.
- Turn off **Show theory** to work out an unknown state from the counts alone.
- Watch an analyzer to see which output each atom takes. Its beams then no
  longer interfere.
- **Fringe plot** draws the share of atoms at a counter against the angle of a
  magnet. **Measure** sends atoms at every 20 degrees.
- Undo and redo with the buttons or Cmd/Ctrl+Z and Cmd/Ctrl+Shift+Z.

The predictions follow every change. If beams meet that cannot be joined, the
predictions go blank and the panel says where.

The panel gives chi-squared for all the counts together, once at least 5 atoms
are expected at every counter that can be reached. The p-value is how often a
correct theory would do at least this badly.

## The physics

`edu.cnu.mdi.spins.model` has no Swing. An `Experiment` is a set of devices and
the connections between them, and `Engine.solve` works out exactly where the
atoms go.

- **Directions** are polar angles in radians. Spin-1 states are listed in the
  order +1, 0, -1.
- **A magnet** turns the spin by its angle about its direction, the same angle
  for spin 1/2 and spin 1. In the original SPINS one step of the magnet setting
  is 10 degrees for spin 1/2 and 5 degrees for spin 1.
- **Unwatched beams** joined at the input of a device interfere. A **watched**
  analyzer records which way each atom went, so its beams do not.
- **Joining beams** at an analyzer or magnet is allowed only if their spin
  states are orthogonal whatever the initial state. No lossless device can merge
  them otherwise, and the engine reports an error. The outputs of one analyzer
  qualify, also with magnets along the analyzer's own axis in the arms.
  A counter accepts any beams.
- **Outputs that are not connected** are reported as exits, so the
  probabilities always add up to 1.

## How it is put together

| Package | Contents |
| --- | --- |
| `edu.cnu.mdi.spins.model` | Experiments and the engine. No Swing. |
| `edu.cnu.mdi.spins.sim` | Counting atoms, and scanning a magnet's angle. No Swing. |
| `edu.cnu.mdi.spins.view` | The bench, its devices and wires, and the fringe plot. |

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

## Credits and license

Based on SPINS, copyright 2002 David H. McIntyre, Oregon State University,
written by Lichun Jia and David H. McIntyre after the original Macintosh program
by Daniel V. Schroeder (*Am. J. Phys.* **61**, 798 (1993)).

Copyright 2026 David Heddle. MDI Spins is free software under the GNU General
Public License, version 3 or (at your option) any later version. See
[LICENSE](LICENSE).
