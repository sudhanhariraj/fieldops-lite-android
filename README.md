# FieldOps Lite

An offline-first Android task management application built with Kotlin and Jetpack Compose.

## Overview

FieldOps Lite is a native Android application designed to help users manage tasks reliably, even when an internet connection is unavailable.

The application uses local persistence and background synchronization to maintain a consistent experience across online and offline states.

## Technology Stack

- Kotlin
- Jetpack Compose
- Material 3
- MVVM and Clean Architecture
- Hilt
- Room Database
- Firebase Authentication
- Cloud Firestore
- Kotlin Coroutines and Flow
- WorkManager

## Architecture

The application follows a layered architecture:

- Presentation: Compose UI and ViewModels
- Domain: Business logic and use cases
- Data: Repository implementations and data sources
- Local: Room database
- Remote: Firebase Cloud Firestore

## Core Features

- User authentication
- Task creation, editing and deletion
- Task priority and status management
- Offline-first local persistence
- Background data synchronization
- Synchronization retry handling
- Conflict detection

## Project Status

Under development.

## Development workflow

Use `main` as the base branch and follow the [branching and CI workflow](docs/branching-strategy.md). Android CI runs on pushes and pull requests to `main`; debug APK artifacts are available only when manually requested.

## License

MIT License
