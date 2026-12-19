# DEVLOG 1

Hey guys, how's everything going?
I'm working on Forza, an application for fitness, made for people who tain at the gym. It will contain workouts, food and steps, all in one place. I'm building it as a Kotlin application.

So far I 
- Started the project (I'm using Android Studio as editor), with gradle
- Created the two themes: dark "iron" and light 
- Icons: a small set of stroke icons, drawn by Claude as vectors (24x24) on my request
- Components: top bar, primary/secondary/ghost buttons, big square buttons, stat blocks, empty states, error and info banners, a number field that accepts comma or dot, and a +/- stepper.
- I also started the DB. Room with 5 tables (custom_exercises, routines, routine_exercises, workouts, sets). Every row has a common updated_at, deleted_at, and a dirty flag. 

# DEVLOG 2
Hey guys, here I am with this app
The content is not so much, but since this was the first week, I spent a lot of time creating the repo, the environment in Android Studio, testing the app on my phone, via Wireless Debug.
This is my first Kotlin app, I really like this language, and thankfully to AI, it's not that difficult to learn a new language rn.

Since last time, the app is really working.
There's now the exercise catalog, that contains 186 exercises.
Also the exercise library can be searched by name and you can filter by muscle group.

Then there's the Session screen, that allows to add exercises, sets, and edit weights.
You can add and modified the weight, the reps and how many series you did.

Lastly there's an history section, that contains all workouts done.

I hope you like this app, even if it's clearly incomplete and needs time to be finished.

# DEVLOG 3
Hey guys, here I am again with Forza

So much time passed, so I have plenty of things to tell you, about what I did
This week I worked on the part you actually use every day at the gym

Routines
- You can now create routines (like "Legday", "Chest"): pick the exercises, set how many sets and how long to rest for each one
- From the Train tab you can start a session straight from a routine, duplicate it, reorder it or delete it
- If an exercise isn't in the catalog, you can create your own

During the session
- You can rename the session, add a note, or throw it away if you started it by mistake
- Every set has a type: warm-up, normal, drop set or to failure. You can also write the RPE (basically how hard it felt, from 1 to 10)
- Rest timer: when you complete a set, the countdown start by itself. There's a bar at the bottom with -15 / +15 seconds and skip. It keeps running with the screens off, and sends a notification with a vibration when it's time for the next set. This thing took me the longest time, because Android doesn't let you just leave a timer running in the background, I had to use AlarmManager

Records and progress
- When you finish a session the app checks your personal records: heaviest weight, most reps, estimated 1RM and total volume. If you beat one, there's a small celebration on screen, if you choose to see special effects
- I made the charts myself with Canvas
- Every exercise now has a progress page: best estimated 1RM, max weight, number of sessions, and the chart

I hope you like the app


# DEVLOG 4
Hey guys, here I am again.
Lately I decided that the app needs a redesign, so I started doing that. It will take me some time, but I promise it will look much better.

Before deciding that, I worked a bit on one feature.
I added weekly stats: the train tab has a "This week" box, that contains how many workouts you did, how many weeks in a row you've trained, and how many sets you did for each muscle group. The last one is the number I check most, to see if I'm skipping legs

I also had to fix some bugs.

This is it, you can now try v0.2.0

Be patient for v0.3.0


# SHIP
Forza v0.2.0

Forza is an offline-first Android app (Kotlin) for people who train in the gym and want to imrpove. It contains:
- Routines, you can build your own routines, with exercises, sets, rest time; you can start a session from a routine, duplicate it, reaorder it and delete it
- There are custom exercises on top of the 168 built-in ones
- There's a rest timer that starts when you complete a set, with -15 / +15 / skip, and a notify when the phone is locked
- Set types (warm-up, normal, drop, to failure) and RPE
- You can set personal records (heaviest weight, most reps, estimated 1RM, volume) with a small celebration when you beat one
- There the progress page for every exericse, with charts I drew with Canvas
- There are weekly stats: workouts, weeks in a row, sets per muscle group
- You can rename, add a note to or discard a session; open any past workout and see every set
- I'm currently working on a new theme, because the UI seems pretty boring now in my opinion

To try it go download forza-0.2.0.apk from the release page on an Android phone (Android 8 or newer) and allow the install


# DEVLOG 5
Hey guys, here I go again.

This week I'm working on the redesign. 
I'm fixing every part of the app and improving the graphic.

For now I rewrote the components, so buttons, lists, bottom sheets and chips.

Now I also rewrote the train tab and the session tba.

When my work with the redesign will be done, I'll start with the food diary.
I hope you like the app.


# DEVLOG 6
Hey guys, here I am with version 0.3

As i promised, I worked on the redesign. I finished it. I went through every single part of the app: the session f.e. is now
a table where you fill weight and reps for each sets, and the rest timer is a bar that stays at the bottom while you rest.
The history, the routine editor, the exercise page and the charts have the same new style, no the hwole app looks like 1 thing, finally.

Then I started the food diary, the last big feature I had in mind

First, I added the tables for the food, so the app can save foods and what you ate. Then the diary screen: it has a ring with
the kcal of the day (next I'm going to add also J for poeple who use that measure), the totals, and one list x each meal, breakfast, lunch,
dinner, snack. With the arrows you can go to the previous or the next day.

To add something, you open a meal and choose between recent, favorites and your own foods, or seach by name. If you can't find what you eat, you can create a food: name, brand, barcode, and the values x 100g (kcal, protein, carbs, ...).

I also fixed the database, because the new tables needed a new version. The app updates it by
itself, so your workouts stay where they are.

This is it, you can now try v0.3

For now you can only use the foods you create yourself. Next I'll work on searching foods online,
the barcode scanner and a daily calorie goal. Be patient for v0.4.


# SHIP 

Forza is an offline-first Android app for people who train in the gym and want to improve in general terms.
It contains: 
- Routines, you can build your own, with exercises, sets and rest time; start a session from a routine, duplicate it, reorder it and delete it
- 100+ built-in exercises for your routines
- A set table for each session with set types (warmup, normal, ...) and RPE
- A rest timer that starts when you complete a set, with -15 / +15 / ski, and a notify when the phone is locked
- Personal records
- Progress page for every exercise, with charts (made with Canvas)
- Weekly stats
- History

