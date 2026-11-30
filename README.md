# Thistle

Thistle is an Android app for interval workouts and counting. You build timers out of blocks of work and rest steps, set how many times each block repeats, and organise them into lists. While a timer runs, the screen takes on the color of the current step, beeps count you down, and Play, Pause and Skip work from the lock screen. There's also a one-off Quick start timer, counters with − and + (optionally counting in sets, and one can sit on the lock screen), and a History of past workouts. Everything is stored on the phone.

It started as a web app. That's been replaced by a splash page at https://thistle.robynm.net, because a web app couldn't give reliable lock-screen controls.

## What's where

```
thistle/
├── README.md              ← this file
├── DESIGN.md              ← Thistle's colors, type and screen rules
├── android/               ← the app (Kotlin + Jetpack Compose); see android/README.md
├── pwa/                   ← the splash page at thistle.robynm.net; see pwa/README.md
├── project-template/      ← the general style and structure templates this project started from
└── .github/workflows/
    ├── android-tests.yml  ← on pull requests that change android/: run the unit tests
    └── deploy.yml         ← on push to main: publish pwa/site/ to GitHub Pages
```

## Building the app

See [android/README.md](android/README.md). In short: open `android/` in Android Studio, connect the phone with USB debugging on, and press Run.

## Deploying the splash page

GitHub Pages serves `pwa/site/` at https://thistle.robynm.net (the domain in `pwa/site/CNAME`). Merging to `main` publishes it.

One-time GitHub setup: Settings → Pages → Source: **GitHub Actions**; set the custom domain there, keep `pwa/site/CNAME` matching it, and turn on **Enforce HTTPS**.
