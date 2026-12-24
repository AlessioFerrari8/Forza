# Forza
Ever dreamed about an app that contains everything for your training, in just one place? 
> This is Forza, made for this purpose, your new favorite offline-first fitness tracker for Android


## Features (v0.4)

- Today: active session or next routine, week streak, calories, water, steps, and latest weight on one screen.
- Routines: build you own routines with exercises, sets and rest time; then start a session from a routine. You can duplicate, reorder and delete them
- Exercise library: browse a built-in catalog of **100+ exercises**, plus custom ones
- Set-by-set logging: track weights, reps and sets in real time during your workout; you can also set type (warm-up, normal, drop, failure) in a table, during the training.
- Rest timer: starts when you complete a set, with `-15` / `+15` / skip and lock screen notification
- Personal records: heaviest weights, most reps, estimated 1RM and volume; there's also a small celebration when you beat one
- Charts and history: per-exercise progress charts, weekly stats (workouts, streak, sets per muscle group), and past sessions you can rename, add notes to, or discard
- Food diary (first version): create custom foods, search, favorites, copy from yesterday, portion logging by meal, plus a quick add for calories/macros when eating out or you don't feel like tracking each food
- Goals and water: Mifflin-St Jeor calculator (BMR, TDEE, editable targets, 7-day view) and water logging (`+250ml`, `+500ml`, custom, undo)
- Body e steps: weight log with chart, 7/30-day delta, WHO BMI once height is set, goal delta, notes, 14 measuraments with previous-entry delta (for people that practice gym for competitions, or wants to track precisely their improvments) and manual steps (Today card, 14 days, 7-day average, goal days)
- Units and language: switch `kg`/`lb`, follows the device language (IT/EN)
- Completely offline: all data stored on your device

## Screenshots
<p align="center">
  <img src="public/Home.jpg" alt="Home" width="250">
  <img src="public/History.jpg" alt="History" width="250">
  <img src="public/Food.jpg" alt="Food" width="250">
</p>

## Installation

1. Go to the [Releases](https://github.com/AlessioFerrari8/Forza/releases) page and download `forza-0.4.apk`
2. Open the downloaded `.apk` file on your Android device (*Android 8.0 or higher*)
3. If prompted, allow installation from unknown sources in your device settings

## What's next

- Automatic steps with Health Connect
- Search foods online and scan barcodes
- Account and sync between devices

## Tech stack

- Kotlin with Jetpack Compose
- SQLLite for localStorage
