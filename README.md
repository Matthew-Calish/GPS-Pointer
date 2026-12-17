# GPS Pointer — Mobile GNSS Surveying, GIS Export, and Spatial AR Visualization

![Platform](https://img.shields.io/badge/Platform-Android_11%2B_(API_30)-3DDC84?style=flat-square)
![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square)
![UI](https://img.shields.io/badge/UI-Jetpack_Compose_(Material_3)-4285F4?style=flat-square)
![GIS](https://img.shields.io/badge/GIS-GeoJSON_%7C_Shapefile_%7C_JTS-2E7D32?style=flat-square)
![AR](https://img.shields.io/badge/AR-ARCore_%7C_SceneView_(Filament)-FF6F00?style=flat-square)

**GPS Pointer** is a native Android application combining field GNSS data acquisition and GIS-compliant vector export with real-time 3D spatial visualization and measurement in Augmented Reality (AR).

Developed by a two-person engineering team as a Bachelor of Engineering (B.Eng.) thesis project in Geoinformatics, the system turns modern Android smartphones into lightweight field surveying and spatial visualization instruments.

---

## Table of Contents

1. [Overview](#overview)
2. [Screenshots and Field Preview](#screenshots-and-field-preview)
3. [Architecture and Core Features](#architecture-and-core-features)
   - [Module 1: GNSS Data Acquisition and GIS Export](#module-1-gnss-data-acquisition-and-gis-export)
   - [Module 2: Spatial Data Visualization and Surveying in AR](#module-2-spatial-data-visualization-and-surveying-in-ar)
4. [Tech Stack](#tech-stack)
5. [Project Structure](#project-structure)
6. [Getting Started](#getting-started)
7. [Authors and Contributions](#authors-and-contributions)

---

## Overview

Modern smartphones integrate multi-constellation GNSS receivers, Inertial Measurement Units (IMUs), magnetometers, and high-resolution cameras capable of Visual-Inertial Odometry (VIO / SLAM). **GPS Pointer** leverages sensor fusion across these hardware subsystems to address three core workflows:

- **Field GNSS Surveying** — capturing geospatial features across multiple surveying modes (single point, time-averaged static observation, polyline, polygon, and polar offset survey) with live constellation diagnostics.
- **GIS Interoperability** — persisting projects in standard **RFC 7946 GeoJSON** and exporting ready-to-use **ESRI Shapefile** datasets (`.shp`, `.shx`, `.dbf`, `.prj`) compatible with desktop GIS software such as QGIS and ArcGIS.
- **Augmented Reality Visualization & 3D Measurement** — projecting georeferenced GIS features directly onto the live camera feed in real-world coordinates and performing local 3D distance and surface area measurements in AR.

Both modules share a unified vector geometry domain model (`Point`, `LineString`, `Polygon`) and reactive application state, allowing seamless transitions between 2D satellite mapping and 3D AR field inspection.

---

## Screenshots and Field Preview

### GNSS Surveying & GIS Module

| Point Surveying & GNSS Diagnostics | Polygon Area & Perimeter Surveying | Project Management & GIS Export |
| :---: | :---: | :---: |
| <img src="docs/images/gnss_point_measurement.jpg" alt="Main GNSS point surveying screen with satellite status" height="380"/> | <img src="docs/images/gnss_polygon_measurement.jpg" alt="Polygon surveying mode with real-time area and perimeter" height="380"/> | <img src="docs/images/gis_project_management.jpg" alt="Project management and ESRI Shapefile export screen" height="380"/> |

### Augmented Reality (AR) Module

| AR Surveying Interface | 3D Polygon Mesh & Area Measurement in AR | Two-Step World Alignment Calibration |
| :---: | :---: | :---: |
| <img src="docs/images/ar_surveying_interface.jpg" alt="AR camera view with 3D targeting crosshair and field controls" height="320"/> | <img src="docs/images/ar_3d_polygon_measurement.jpg" alt="3D Filament polygon mesh with edge lengths and surface area in AR" width="390"/> | <img src="docs/images/ar_world_calibration.jpg" alt="Camera yaw and magnetic azimuth world-node calibration controls" width="185"/> |

---

## Architecture and Core Features

The application follows a **Single-Activity** architecture built with **Jetpack Compose (Material 3)** and centralized state management via `AndroidViewModel`. File I/O (GeoJSON serialization, binary Shapefile generation) and long-duration static GNSS observation loops execute asynchronously using **Kotlin Coroutines**.

### Module 1: GNSS Data Acquisition and GIS Export

Responsible for interfacing with Android location subsystems, spherical geodetic computations, interactive cartographic rendering, and GIS file persistence:

- **High-Accuracy GNSS Acquisition & Diagnostics**:
  - Continuous coordinate, altitude, and horizontal accuracy streaming via `FusedLocationProviderClient` (`PRIORITY_HIGH_ACCURACY`).
  - Real-time satellite constellation monitoring through `GnssStatus.Callback`, tracking the exact count of satellites actively used in the navigation fix (`usedInFix`) and evaluating live `FIX` / `No FIX` status.
  - Raw NMEA sentence parsing (`$GPGGA` via `OnNmeaMessageListener`) for ellipsoidal height and geoid separation extraction.
- **Four Field Surveying Modes**:
  - **Point** — instantaneous single-epoch point capture as well as **Averaged (Long) Static Measurement**, filtering out degraded epochs (`accuracy <= 15 m`) and computing real-time Haversine dispersion metrics.
  - **Polyline (`LineString`)** — multi-vertex path capture with live geodesic length calculation in meters.
  - **Polygon** — closed-ring area capture with real-time perimeter and surface area calculation (local equirectangular planar projection around mean latitude combined with the Shoelace formula).
  - **Polar Survey** — indirect target point determination from a base station using directional bearing (assisted by live device azimuth) and horizontal distance via the direct geodetic problem on a sphere.
- **Interactive Satellite Map**:
  - Built on **Google Maps SDK for Android (`maps-compose`)** with satellite imagery, rendering vector overlays (points, polylines, polygons with interior holes) and a dynamic geodesic True North indicator vector.
- **Project Lifecycle & Custom Binary GIS Export**:
  - Internal project storage serialized as **RFC 7946 GeoJSON (`FeatureCollection`)** via `kotlinx.serialization`, bundled with structured project metadata (UUID, author, description, timestamps, CRS definition, schema version).
  - Custom low-level binary **ESRI Shapefile Exporter** built on **LocationTech JTS (`jts-core`)** and `java.nio.ByteBuffer` (handling mixed Big-Endian and Little-Endian byte ordering per the ESRI specification). Automatically partitions mixed project geometries into typed layers (`_points`, `_lines`, `_polygons`) and generates complete `.shp`, `.shx`, dBase III `.dbf`, and WKT `.prj` (`EPSG:4326` / WGS 84) file sets.

### Module 2: Spatial Data Visualization and Surveying in AR

Combines **Google ARCore** visual-inertial tracking with hardware orientation sensors and the **SceneView / Google Filament** 3D rendering engine:

- **Geographic World-Node Alignment**:
  - Computes device orientation through sensor fusion of `TYPE_ACCELEROMETER` and `TYPE_MAGNETIC_FIELD` using `SensorManager.getRotationMatrix`.
  - Applies automatic magnetic declination correction toward True North using the World Magnetic Model (`GeomagneticField`) parameterized by the user's live GNSS latitude, longitude, altitude, and timestamp.
  - Stabilizes heading readings via a rolling azimuth buffer and provides a two-step manual scene calibration workflow (`Cam Yaw` + `Azimuth`) to compensate for local ferromagnetic interference and gyroscope drift.
- **GIS-to-AR Coordinate Transformation**:
  - Projects WGS 84 `(Lat, Lng)` coordinates from active GIS projects into metric local tangent-plane ARCore `Pose` coordinates (`latLngToPose`) relative to the observer's origin.
  - Reconstructs imported GIS points, line segments, and closed polygons with 3D dimension labels directly in the real-world camera view.
- **3D Surveying Algorithms in Augmented Reality**:
  - Places spatial `AnchorNode` markers either at the physical device position or via a 3D camera-locked targeting crosshair (`crosshair.glb`).
  - Constructs 3D distance segments between anchors by computing spatial pitch/yaw vectors and scaling cylindrical 3D geometry.
  - Detects automatic 3D polygon closure when a newly placed vertex falls within a spatial Euclidean threshold of the initial vertex.
  - Performs procedural polygon fan triangulation directly on **Google Filament** GPU buffers (`VertexBuffer`, `IndexBuffer`, `MeshNode`) shaded with a custom compiled Filament material (`polygon_material.filamat`).
  - Computes true 3D surface area in arbitrary planes by summing half-magnitudes of 3D vector cross products across constituent triangles.
- **3D Rendering Optimization & Spatial UI**:
  - Implements `ModelInstance` object pooling for 3D `.glb` character glyphs (`0-9`, `.`, `m`, `²`), enabling dynamic 3D measurement labels (`m`, `m²`) above edges and polygon centroids without main-thread asset loading stalls.
  - Renders a world-oriented 3D spatial compass (`compass.glb`) that tracks camera translation while preserving True North alignment.

---

## Tech Stack

| Category | Technologies & Libraries |
| :--- | :--- |
| **Language & Concurrency** | Kotlin, Kotlin Coroutines & Flow, Kotlinx Serialization (`json`) |
| **User Interface** | Jetpack Compose, Material Design 3, Navigation Compose, AndroidX Lifecycle (`AndroidViewModel`, `LiveData`, `StateFlow`) |
| **GNSS & Location** | Google Play Services Location (`FusedLocationProviderClient`), Android `LocationManager` (`GnssStatus`, `OnNmeaMessageListener`) |
| **Cartography & GIS** | Google Maps SDK for Android (`maps-compose`, `android-maps-utils`), LocationTech JTS Topology Suite (`jts-core` 1.20), RFC 7946 GeoJSON, Custom Binary ESRI Shapefile Writer (`.shp`, `.shx`, `.dbf`, `.prj`) |
| **Augmented Reality & 3D** | Google ARCore (`Session`, `Anchor`, `Pose`, Environmental HDR, Depth API), SceneView (`arsceneview` 2.2.1), Google Filament (`Engine`, `VertexBuffer`, `IndexBuffer`, `.filamat`, `.glb` assets) |
| **IMU & Magnetic Sensors** | Android `SensorManager` (`TYPE_ACCELEROMETER`, `TYPE_MAGNETIC_FIELD`), `GeomagneticField` (World Magnetic Model declination) |
| **Persistence** | Jetpack DataStore Preferences, Internal App Storage (GeoJSON / JSON), External Storage (Shapefile export) |
| **Build System** | Gradle (Kotlin DSL), Min SDK 30 (Android 11), Target SDK 35 |

---

## Project Structure

```text
app/src/main/
├── assets/
│   ├── materials/                # Compiled Google Filament materials (.filamat)
│   └── models/                   # 3D glTF binary assets (.glb): markers, compass, crosshair, 3D glyphs
├── java/com/pstryksoft/gpspointer035/
│   ├── ar/
│   │   ├── commonComputations.kt # WGS84 -> AR Pose projection, quaternion yaw extraction, 3D cross-product area
│   │   └── nodesManager.kt       # AR anchor nodes, Filament polygon mesh builders, 3D model instance pooling
│   ├── database/
│   │   ├── GeoFeatures.kt        # Vector feature data models
│   │   ├── Geometry.kt           # Geometry hierarchy (Point, LineString, Polygon) & geodesic helpers
│   │   ├── ProjectMeta.kt        # Project metadata schema (CRS, author, timestamps, version)
│   │   └── funs/                 # Asynchronous GeoJSON & metadata serialization/deserialization
│   ├── exportManager/
│   │   └── exportManager.kt      # Low-level binary ESRI Shapefile writer (.shp, .shx, .dbf, .prj) using JTS
│   ├── map/
│   │   └── map.kt                # Satellite map composable, GIS vector rendering, and North indicator
│   ├── panels/                   # Measurement control panels (Point, Line, Polygon, Polar)
│   ├── screens/
│   │   ├── HomeScreen.kt         # Main GNSS map surveying screen and satellite status UI
│   │   ├── AR_Screen.kt          # ARCore/SceneView screen, world calibration, and 3D measurement controls
│   │   └── DataScreen.kt         # Project management, metadata inspection, and GIS export screen
│   ├── MainActivity.kt           # Location lifecycle, NMEA listener, static averaging loop, top-level navigation
│   ├── mainViewModel.kt          # Shared reactive state, IMU/magnetometer sensor fusion, GNSS callbacks
│   └── mesManager.kt             # Geometry capture and geodetic calculation logic across surveying modes
└── AndroidManifest.xml
```

---

## Getting Started

### Device Requirements

- A physical Android device running **Android 11 (API 30)** or higher equipped with:
  - Hardware GNSS receiver, accelerometer, and magnetometer,
  - **Google Play Services for AR (ARCore)** support for the AR module.

### Option 1: Quick Install (Pre-built APK)

To test the application immediately without setting up a development environment or configuring API keys:

1. Navigate to the [**Releases**](../../releases/latest) section of this repository.
2. Download the latest `.apk` file onto your Android device and install it (allow installation from external sources if prompted).
3. Launch **GPS Pointer** and grant fine location (`ACCESS_FINE_LOCATION`) and camera (`CAMERA`) permissions.

### Option 2: Build from Source

Requires **Android Studio** Ladybug (or newer) with JDK 17+ and Android SDK 35/36.

1. Clone the repository:
   ```bash
   git clone https://github.com/Matthew-Calish/GPS-Pointer.git
   cd GPSpointer035
   ```
2. Configure your **Google Maps SDK for Android** API key:
   - Create an API key in the Google Cloud Console with **Maps SDK for Android** enabled.
   - Add the key to `local.properties` in the root project directory (excluded from version control via `.gitignore`):
     ```properties
     MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
     ```
3. Open the project in **Android Studio**, allow Gradle to sync dependencies, and run the `app` configuration on a connected physical device.

### Exported GIS Files Location

Exported ESRI Shapefile datasets (`.shp`, `.shx`, `.dbf`, `.prj`) are saved to user-accessible external storage under:
`Android/data/com.pstryksoft.gpspointer035/files/Documents/export/`

---

## Authors and Contributions

This project was developed collaboratively as a two-module Bachelor of Engineering thesis:

- **Patryk Kusper** — *GNSS Data Acquisition, Geodetic Processing, and GIS Export Module* (Android Location API & raw GNSS satellite status integration, single/averaged/linear/polygon/polar surveying modes, Google Maps SDK integration, GeoJSON persistence, and custom binary ESRI Shapefile exporter).
- **Mateusz Kalisz** — *Spatial Data Visualization and 3D Measurement in Augmented Reality Module* (accelerometer/magnetometer sensor fusion with magnetic declination correction, ARCore/SceneView world-node alignment and calibration, WGS 84 to AR 3D coordinate transformation, 3D distance and polygon mesh triangulation on Google Filament, and instanced 3D text/model rendering).
