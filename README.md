```
 ╔══════════════════════════════════════════════╗
 ║   🌸  Android + Flask REST API  🌸           ║
 ║        Práctica 2 – Aplicación Móvil         ║
 ╚══════════════════════════════════════════════╝
```

> Aplicación Android en **Kotlin** que consume un backend REST dockerizado (Python · Flask · SQLite).
> Implementa registro, login y navegación entre pantallas usando **Retrofit 2**.

---

## 🗂️ Estructura de la app

```
📦 app
 ┣ 📄 MainActivity.kt        ← Pantalla de login + verificación de API
 ┣ 📄 RegisterActivity.kt    ← Pantalla de registro
 ┣ 📄 WelcomeActivity.kt     ← Pantalla de bienvenida tras login exitoso
 ┣ 📄 ApiService.kt          ← Interfaz Retrofit con los endpoints
 ┗ 📄 AndroidManifest.xml    ← Permisos de Internet + cleartext traffic
```

---

## ✨ Ejercicios implementados

| # | Ejercicio | Descripción |
|---|-----------|-------------|
| 1 | 🔌 Verificación de API | GET `/` al iniciar la app, muestra estado en pantalla |
| 2 | 📝 Registro | POST `/register`, maneja usuario nuevo y duplicado |
| 3 | 🔑 Login | POST `/login`, navega a bienvenida o muestra error |
| 4 | 🛡️ Errores de red | Captura fallos de conexión con mensaje amigable |

---

## 🐳 Levantar el backend

### Requisitos previos
- 🐳 **Docker Desktop** instalado y en ejecución
- 🔧 **Git** instalado
- 📱 **Android Studio** con emulador AVD (API 24+)

### Paso 1 — Clonar el repositorio del backend

```bash
git clone <URL-del-repositorio-del-profesor>
cd Docker-Flask/ORM
```

### Paso 2 — Construir y arrancar el contenedor

```bash
docker compose up --build
```

Cuando veas esto en la terminal, el servidor está listo:

```
 * Running on http://0.0.0.0:5000
 * Debug mode: on
```

### Paso 3 — Probar los endpoints (opcional ✅)

```bash
# Verificar que la API está viva
curl http://localhost:5000/

# Registrar un usuario nuevo
curl -X POST http://localhost:5000/register \
     -H "Content-Type: application/json" \
     -d "{\"username\":\"alumno01\",\"password\":\"pass123\"}"

# Iniciar sesión
curl -X POST http://localhost:5000/login \
     -H "Content-Type: application/json" \
     -d "{\"username\":\"alumno01\",\"password\":\"pass123\"}"
```

---

## 📡 Endpoints expuestos

| Método | Endpoint | Descripción | Auth |
|--------|----------|-------------|------|
| GET | `/` | Verifica que la API está activa | No |
| POST | `/register` | Registra un nuevo usuario (bcrypt) | No |
| POST | `/login` | Autentica un usuario existente | No |

**Puerto:** `5000` (mapeado al mismo puerto del host)
**Tech stack:** Python 3.9 · Flask · Flask-SQLAlchemy · Flask-Bcrypt · SQLite · Docker Compose

---

## 📱 Dirección IP desde Android

> ⚠️ El emulador **no puede usar `localhost`** directamente — usa la IP especial:

| Entorno | URL base en Android |
|---------|---------------------|
| 🖥️ Emulador AVD (Android Studio) | `http://10.0.2.2:5000` |
| 📱 Dispositivo físico (Wi-Fi) | `http://<IP-de-tu-PC>:5000` |

Para encontrar tu IP en Windows: `ipconfig` → busca "Dirección IPv4"

---

## 🚀 Compilar y ejecutar la app Android

1. Abre el proyecto en **Android Studio**
2. Asegúrate de que el backend esté corriendo (`docker compose up --build`)
3. Selecciona un emulador AVD (API 24+) y presiona ▶️ **Run**
4. La app mostrará automáticamente el estado de conexión con el servidor

---

## 📸 Capturas de pantalla

### Ejercicio 1 — Verificación de API (Docker corriendo 🐳)
![Docker parte 1](screenshots/dockeruno.jfif)
![Docker parte 2](screenshots/dockerdos.jfif)

### Ejercicio 2 — Pantalla de registro
![Formulario de registro](screenshots/crearcuentauno.jfif)

### Ejercicio 2 — Registro exitoso ✅
![Registro exitoso](screenshots/registradocorrecto.jfif)

### Ejercicio 2 — Usuario duplicado ❌
![Usuario duplicado](screenshots/registradoincorrecto.jfif)

### Ejercicio 3 — Login exitoso ✅
![Login exitoso](screenshots/iniciocorrecto.jfif)

### Ejercicio 3 — Pantalla de bienvenida 🎉
![Bienvenida](screenshots/bienvenida.jfif)

### Ejercicio 3 — Login fallido ❌
![Login fallido](screenshots/inicioincorrecto.jfif)

### Ejercicio 4 — Error de red (Docker apagado) 🔌
![Error de red](screenshots/dockerapagado.jfif)

---

```
 (っ◔◡◔)っ  ¡Hecho con amor y mucho café!  ☕
```
