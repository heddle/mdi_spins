# Changelog

## [Unreleased]

## [0.1.9] - 2026-12-29

- The numbers at a beam stop no longer vanish when a device is in the way. They go
  one above the other, or under or over the stop or its device, wherever there is
  room. If there is none, three dots show that there is something to read: point at
  them. Pointing at the bar or its numbers now works too, not only at the output.
- The percentages in a counter no longer spill over its sides in a small window.

## [0.1.8] - 2026-12-27

- **Beam stops**: an output with no wire now ends in a small bar that shows the
  share of the atoms leaving there, measured and in theory. The final counters and
  the stops add up to 100%. This takes the place of the line under the results.
- χ² treats each unconnected output as a result of its own, not all of them
  as one. It now waits until each expects at least 5 atoms.
- Uses MDI 3D 1.0.5.

## [0.1.7] - 2026-12-25

- **Save Image**: right-click any view to save a picture of it or copy it to the
  clipboard, at up to 4 times its size.
- Uses MDI 1.3.0.

## [0.1.6] - 2026-12-24

- An information page for each view: how to use it, how to read it and the physics
  behind it. Click the **i** button.

## [0.1.5] - 2026-12-24

- **User state**: type the gun's state vector, along X, Y or Z for spin 1/2 and
  spin 1. Earlier versions cannot open experiments that use this.
- The panel scrolls if the window is too short for it.

## [0.1.4] - 2026-12-24

- SU(3): atoms with three states, analyzers and magnets set to the Gell-Mann
  matrices, and a lab to introduce them. The original's number 8 is here as Sz,
  beside the real λ8. Earlier versions cannot open SU(3) experiments.

## [0.1.3] - 2026-12-24

- A counter has an output. Connect it and the counter passes atoms on, so it can
  go anywhere on a path. In one arm of an interferometer it removes the fringes.
  Earlier versions cannot open experiments that use this.
- A new device dropped on a wire is inserted there, and the devices around it
  move apart if there is no room.

## [0.1.2] - 2026-12-24

- A **Connect** tool in the palette wires devices by clicking an output and then
  the device it feeds. Devices cannot move while it is on. Press Esc to stop.
- An output lights up when the mouse is over it.

## [0.1.1] - 2026-12-24

- A wire can be dragged from anywhere on an analyzer's white output box, not just
  near its edge.

## [0.1.0] - 2026-12-24

First release.

- The physics engine: spin 1/2 and spin 1, with analyzers, magnets and counters
  in any loop-free arrangement, exact probabilities, and sampling of single atoms.
- The bench: place, move and connect devices, change their settings, and see the
  probabilities at once, with undo and redo.
- Atoms: send them singly, in batches or continuously, and compare the counts
  with theory. A plot shows the counts against the angle of a magnet.
- Save and open experiments, and ten labs with notes. Opening can be undone.
- A Bloch sphere in 3D shows the spin of the atoms at any device or wire, for
  spin 1/2.
- A runnable ZIP that needs Java 17 or later and no build.
