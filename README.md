# ClinicCare — Clinic Management System

## Project Overview

ClinicCare is a Java-based desktop application developed
as part of the Object-Oriented Programming course at
BITS Pilani, Dubai Campus.

The application provides a centralized system for managing
patients, doctors, appointments, billing and clinic activities.

## Features

- Patient registration, search and record management
- Doctor management and active doctor tracking
- Appointment booking, rescheduling and cancellation
- Appointment status management
- Bill generation and payment tracking
- CSV export for clinic records
- Dashboard displaying clinic statistics
- Persistent storage using SQLite
- Input validation and exception handling

## Technologies Used

- Java 17
- Java Swing
- SQLite
- JDBC
- Apache Maven
- Git and GitHub

## Prerequisites

- JDK 17 or newer
- Apache Maven
- A graphical desktop environment

## Installation and Execution

Clone the repository:

```bash
git clone https://github.com/shreywv2007/ClinicCare---OOP-Project.git
cd ClinicCare---OOP-Project
```

Compile and run the application:

```bash
mvn clean compile exec:java -Dexec.mainClass=com.cliniccare.Main
```

The SQLite database is initialized automatically when the
application starts.

## Project Architecture

- model: Entity classes and application data
- dao: Database access and CRUD operations
- database: Database connection and initialization
- service: Business logic
- interfaces: Shared application contracts
- exceptions: Custom exception handling
- ui: Java Swing graphical interfaces
- util: Shared input validation
- Main.java: Application entry point

## Object-Oriented Programming Concepts

- Encapsulation through private fields and access methods
- Inheritance through shared model classes
- Polymorphism through method overriding
- Abstraction through interfaces and repository contracts
- Exception handling through custom exceptions
- Composition through integrated application components

## Team Responsibilities

| Member | Responsibility |
|--------|----------------|
| Member 1 | Database architecture and shared contracts |
| Member 2 | Patient management |
| Member 3 | Doctor management |
| Member 4 | Appointment management |
| Member 5 | Billing, payments and CSV exports |
| Member 6 | Dashboard, validation and application integration |

## Testing

The project has been verified through Maven compilation,
database smoke tests, doctor management tests, input
validation tests and manual end-to-end workflow testing.

To compile the test classes:

```bash
mvn clean test-compile
```

## Version

ClinicCare v1.0

Developed as an academic Object-Oriented Programming project.
