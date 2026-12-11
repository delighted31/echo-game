# ECHO

A stealth maze game written in pure Java (Swing). You are blind in the dark:
send a sonar ping to see the walls, but the creatures in the maze can hear it.

## Features
- Randomly generated maze on every level
- Sound travels through the corridors (breadth-first search), not through walls
- Monsters that wander, listen and hunt
- Decoy stones, sneaking, lives, levels and a saved high score
- Synthesised sound effects, no external libraries or asset files

## Requirements
JDK 17 or newer.

## Run
From the project folder:

    javac -d out -sourcepath src src/echo/Main.java
    java -cp out echo.Main

## Controls
| Key | Action |
|---|---|
| Arrows / WASD | Move |
| Shift | Sneak (silent) |
| Space | Sonar ping |
| Q | Throw a decoy stone |
| P | Pause |
| Enter | Start / continue |

## Goal
Collect the 3 gold shards, then reach the green exit.
