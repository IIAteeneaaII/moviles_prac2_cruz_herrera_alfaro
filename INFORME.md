# Práctica 2 — Aplicación Android con CRUD y Autenticación sobre Servicio REST Dockerizado

---

## Portada

| Campo           | Información                                      |
|-----------------|--------------------------------------------------|
| **Nombres**     | Arely Amairani Cruz Rodríguez, Hugo Herrera Pelcastre y Alfaro |
| **Boleta**      | 2022630517                                       |
| **Asignatura**  | Desarrollo de Aplicaciones Móviles Nativas       |
| **Profesor**    | Gabriel Hurtado Avilés                           |
| **Fecha**       | 27 de marzo de 2026                              |
| **Institución** | Instituto Politécnico Nacional — ESCOM           |

---

## 1. Introducción

### 1.1 Descripción General del Proyecto

Esta práctica desarrolla un sistema completo de gestión de tareas compuesto por dos partes principales:

1. **Backend REST dockerizado** — Un servicio web construido con Flask (Python) y SQLAlchemy que expone endpoints para autenticación de usuarios y operaciones CRUD sobre un recurso llamado *tareas*.
2. **Aplicación Android nativa** — Una app desarrollada en Kotlin que consume dicho servicio REST, utilizando Retrofit como cliente HTTP y Material Design para la interfaz de usuario.

El proyecto integra conceptos fundamentales de seguridad web: encriptación de contraseñas en dos capas (SHA-256 en el cliente + bcrypt en el servidor), gestión segura de sesiones con tokens de alta entropía vinculados a la IP y al User-Agent del cliente (protección anti-hijacking).

### 1.2 Decisiones de Diseño

| Decisión | Justificación |
|---|---|
| **Flask + SQLAlchemy** | Minimalista, fácil de dockerizar, ORM integrado evita SQL manual |
| **SQLite** | Sin configuración adicional; suficiente para una práctica universitaria |
| **Retrofit 2** | Cliente HTTP tipado para Android; simplifica serialización JSON con Gson |
| **NavigationDrawer** | Patrón de navegación estándar en Material Design para apps con múltiples secciones |
| **SHA-256 + bcrypt** | Doble capa: el hash SHA-256 protege la contraseña en tránsito; bcrypt la protege en reposo |
| **Token binding (IP + UA)** | Invalida tokens robados al detectar cambio de IP o User-Agent |

### 1.3 Tecnologías Utilizadas

**Backend:**
- Python 3.9, Flask 3.x
- Flask-SQLAlchemy, Flask-Bcrypt, Flask-Cors
- SQLite (base de datos embebida)
- Docker, Docker Compose

**Android:**
- Kotlin, Android SDK 36 (min SDK 24)
- Retrofit 2.9 + Gson Converter
- Material Design 3 (Material Components)
- RecyclerView, DrawerLayout, NavigationView
- SharedPreferences (almacenamiento local del token)
- `java.security.MessageDigest` (SHA-256)

---

## 2. Desarrollo

### 2.1 Parte 1 — Backend REST Dockerizado

#### 2.1.1 Estructura de Archivos

```
Docker-Flask/ORM/
├── app.py              ← Aplicación Flask principal
├── requirements.txt    ← Dependencias Python
├── Dockerfile          ← Imagen Docker
└── docker-compose.yml  ← Orquestación del contenedor
```

#### 2.1.2 Modelos de Datos

La base de datos SQLite contiene tres tablas:

**`usuarios`** — Almacena los datos de los usuarios registrados.

| Campo      | Tipo       | Descripción                        |
|------------|------------|------------------------------------|
| id         | INTEGER PK | Identificador único                |
| nombre     | TEXT       | Nombre completo del usuario        |
| email      | TEXT UNIQUE| Correo electrónico (clave de login)|
| password   | TEXT       | Hash bcrypt de la contraseña       |
| created_at | DATETIME   | Fecha de registro                  |

**`sesiones`** — Tokens de sesión con binding de seguridad.

| Campo      | Tipo    | Descripción                          |
|------------|---------|--------------------------------------|
| token      | TEXT UNIQUE | Token hexadecimal de 64 caracteres |
| usuario_id | INTEGER FK | Usuario propietario de la sesión   |
| ip         | TEXT    | IP del cliente al momento del login  |
| user_agent | TEXT    | User-Agent del cliente               |
| expires_at | DATETIME| Fecha de expiración (24 horas)       |

**`tareas`** — Recurso principal de la aplicación.

| Campo      | Tipo    | Descripción                                  |
|------------|---------|----------------------------------------------|
| id         | INTEGER PK | Identificador único                       |
| titulo     | TEXT    | Título descriptivo de la tarea               |
| descripcion| TEXT    | Detalles adicionales (opcional)              |
| estado     | TEXT    | `pendiente` / `en_progreso` / `completada`   |
| usuario_id | INTEGER FK | Usuario propietario de la tarea          |

#### 2.1.3 Endpoints Implementados

| Método | Ruta               | Autenticación | Descripción                   |
|--------|--------------------|:---:|-------------------------------|
| GET    | `/`                | No  | Estado del servidor           |
| POST   | `/auth/register`   | No  | Registro de usuario           |
| POST   | `/auth/login`      | No  | Login → devuelve token        |
| POST   | `/auth/logout`     | Sí  | Invalida el token activo      |
| GET    | `/tareas`          | Sí  | Lista todas las tareas        |
| GET    | `/tareas/<id>`     | Sí  | Obtiene una tarea por ID      |
| POST   | `/tareas`          | Sí  | Crea una nueva tarea          |
| PUT    | `/tareas/<id>`     | Sí  | Actualiza una tarea existente |
| DELETE | `/tareas/<id>`     | Sí  | Elimina una tarea             |

#### 2.1.4 Fragmento Clave — Middleware de Autenticación

El decorador `@token_requerido` protege todos los endpoints de tareas. Verifica que el token exista, no haya expirado y que la IP y el User-Agent del cliente coincidan con los del momento del login:

```python
def token_requerido(f):
    @functools.wraps(f)
    def decorated(*args, **kwargs):
        auth_header = request.headers.get('Authorization', '')
        if not auth_header.startswith('Bearer '):
            return jsonify({'error': 'Token de autenticación requerido'}), 401

        token      = auth_header.split(' ', 1)[1]
        ip_cliente = request.remote_addr
        user_agent = request.headers.get('User-Agent', '')

        sesion = Sesion.query.filter_by(token=token).first()
        if not sesion:
            return jsonify({'error': 'Token inválido o expirado'}), 401

        if sesion.expires_at < datetime.utcnow():
            db.session.delete(sesion)
            db.session.commit()
            return jsonify({'error': 'Token expirado'}), 401

        # Protección anti-robo de sesión
        if sesion.ip != ip_cliente or sesion.user_agent != user_agent:
            db.session.delete(sesion)
            db.session.commit()
            return jsonify({'error': 'Sesión inválida: posible robo detectado'}), 401

        g.usuario = sesion.usuario
        return f(*args, **kwargs)
    return decorated
```

#### 2.1.5 Fragmento Clave — Registro con Doble Encriptación

```python
@app.route('/auth/register', methods=['POST'])
def register():
    data     = request.get_json() or {}
    nombre   = data.get('nombre', '').strip()
    email    = data.get('email',  '').strip().lower()
    password = data.get('password', '')

    # La contraseña ya llegó hasheada con SHA-256 desde el cliente
    # Aquí se aplica bcrypt como segunda capa de protección en reposo
    password_hash = bcrypt.generate_password_hash(password).decode('utf-8')
    nuevo_usuario = Usuario(nombre=nombre, email=email, password=password_hash)
    db.session.add(nuevo_usuario)
    db.session.commit()
    ...
```

#### 2.1.6 Dockerfile y Docker Compose

```dockerfile
FROM python:3.9-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY . .
EXPOSE 5000
CMD ["python", "app.py"]
```

```yaml
services:
  web:
    build: .
    ports:
      - "5000:5000"
    volumes:
      - .:/app
    environment:
      - FLASK_ENV=development
```

Para ejecutar: `docker-compose up` desde `Docker-Flask/ORM/`.

![Docker ejecutándose](screenshots/dockeruno.jfif)
![Contenedor activo](screenshots/dockerdos.jfif)

---

### 2.2 Parte 2 — Aplicación Android

#### 2.2.1 Estructura de Archivos Clave

```
app/src/main/
├── java/com/example/tareano3/
│   ├── MainActivity.kt         ← Login + NavigationDrawer
│   ├── RegisterActivity.kt     ← Registro de usuario
│   ├── TareasActivity.kt       ← CRUD de tareas
│   ├── TareasAdapter.kt        ← RecyclerView Adapter
│   ├── ApiService.kt           ← Interfaz Retrofit
│   ├── LoginRequest.kt / LoginResponse.kt
│   ├── RegisterRequest.kt / RegisterResponse.kt
│   ├── Tarea.kt / TareaRequest.kt / TareaResponse.kt
│   └── GenericResponse.kt / UsuarioInfo.kt
└── res/
    ├── layout/
    │   ├── activity_main.xml       ← DrawerLayout + formulario login
    │   ├── activity_register.xml   ← Formulario de registro
    │   ├── activity_tareas.xml     ← RecyclerView + FAB
    │   ├── item_tarea.xml          ← Tarjeta de cada tarea
    │   ├── dialog_tarea.xml        ← Formulario crear/editar
    │   └── nav_header.xml          ← Encabezado del drawer
    ├── menu/nav_menu.xml           ← Opciones del NavigationDrawer
    └── drawable/
        ├── bg_estado.xml           ← Fondo redondeado de estado
        └── ic_nav_*.xml            ← Íconos del menú
```

#### 2.2.2 NavigationDrawer — Menú de Navegación

La `MainActivity` actúa como contenedor principal con un `DrawerLayout`. El menú lateral ofrece cuatro opciones: **Inicio de Sesión**, **Registro de Usuario**, **Mis Tareas (CRUD)** y **Cerrar Sesión**.

```kotlin
// Configurar Toolbar y DrawerLayout
val toggle = ActionBarDrawerToggle(
    this, drawerLayout, toolbar,
    R.string.navigation_drawer_open,
    R.string.navigation_drawer_close
)
drawerLayout.addDrawerListener(toggle)
toggle.syncState()

// Manejar selección del menú
navView.setNavigationItemSelectedListener { item ->
    drawerLayout.closeDrawer(GravityCompat.START)
    when (item.itemId) {
        R.id.nav_register -> startActivity(Intent(this, RegisterActivity::class.java))
        R.id.nav_tareas   -> abrirTareas()
        R.id.nav_logout   -> cerrarSesion(navView)
    }
    true
}
```

![Menú de bienvenida con NavigationDrawer](screenshots/bienvenida.jfif)

#### 2.2.3 Registro de Usuario con Contraseña Encriptada

El formulario de registro solicita nombre completo, email, contraseña y confirmación. Antes de enviar la petición HTTP, la contraseña se hashea con SHA-256:

```kotlin
private fun hashSHA256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes  = digest.digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}
```

El backend recibe este hash y lo vuelve a encriptar con bcrypt, logrando una protección de doble capa.

![Pantalla de registro - formulario](screenshots/crearcuentauno.jfif)
![Registro exitoso](screenshots/registradocorrecto.jfif)
![Registro fallido (usuario existente)](screenshots/registradoincorrecto.jfif)

#### 2.2.4 Inicio de Sesión y Almacenamiento del Token

Tras un login exitoso, el servidor devuelve un token de 64 caracteres hexadecimales. La app lo guarda en `SharedPreferences` junto con el nombre y email del usuario:

```kotlin
prefs.edit().apply {
    putString("token",  body.token)
    putString("nombre", body.usuario?.nombre)
    putString("email",  body.usuario?.email)
    apply()
}
```

Todas las peticiones posteriores incluyen este token en el encabezado `Authorization: Bearer <token>`.

![Inicio de sesión correcto](screenshots/iniciocorrecto.jfif)
![Inicio de sesión incorrecto](screenshots/inicioincorrecto.jfif)

#### 2.2.5 CRUD de Tareas

La `TareasActivity` presenta una lista de tareas en un `RecyclerView`. Cada tarjeta muestra título, descripción y una etiqueta de estado coloreada:

- 🟠 **Pendiente** — naranja
- 🔵 **En Progreso** — azul
- 🟢 **Completada** — verde

**Crear tarea** — El FAB (botón flotante ＋) abre un diálogo con campos de título, descripción y un Spinner para el estado. Se llama `POST /tareas`.

**Editar tarea** — El botón de lápiz abre el mismo diálogo prellenado con los datos actuales. Se llama `PUT /tareas/{id}`.

**Eliminar tarea** — El botón de papelera muestra un AlertDialog de confirmación antes de llamar `DELETE /tareas/{id}`.

```kotlin
// Fragmento del Adapter: cambiar color del estado dinámicamente
val colorFondo = when (tarea.estado) {
    "pendiente"   -> Color.parseColor("#FF9800")
    "en_progreso" -> Color.parseColor("#2196F3")
    "completada"  -> Color.parseColor("#4CAF50")
    else          -> Color.parseColor("#9C27B0")
}
holder.tvEstado.setBackgroundColor(colorFondo)
```

#### 2.2.6 Interfaz Retrofit — ApiService

La interfaz `ApiService` declara todos los endpoints con anotaciones de Retrofit, incluyendo el encabezado de autorización:

```kotlin
@GET("/tareas")
fun getTareas(@Header("Authorization") token: String): Call<TareasListResponse>

@POST("/tareas")
fun createTarea(
    @Header("Authorization") token: String,
    @Body tarea: TareaRequest
): Call<TareaResponse>

@DELETE("/tareas/{id}")
fun deleteTarea(
    @Header("Authorization") token: String,
    @Path("id") id: Int
): Call<GenericResponse>
```

---

### 2.3 Flujo Completo de la Aplicación

```
[Inicio de la App]
       │
       ▼
[MainActivity — Login + NavigationDrawer]
       │
       ├──► [RegisterActivity] ──► POST /auth/register
       │
       └──► Login exitoso ──► POST /auth/login
                  │
                  ▼
         [Token guardado en SharedPreferences]
                  │
                  ▼
         [TareasActivity — CRUD]
                  │
                  ├──► GET  /tareas        (listar)
                  ├──► POST /tareas        (crear)
                  ├──► PUT  /tareas/{id}   (editar)
                  └──► DELETE /tareas/{id} (eliminar)
```

---

## 3. Conclusiones

### 3.1 Retos Enfrentados

1. **Seguridad de sesiones** — Implementar la protección anti-hijacking mediante el binding de IP y User-Agent requirió entender cómo Flask y el emulador de Android manejan las direcciones IP internas. La dirección `10.0.2.2` del emulador llega al servidor Docker como una IP del puente de red, lo cual fue necesario tomar en cuenta en las pruebas.

2. **Doble encriptación de contraseñas** — Coordinar el SHA-256 en el cliente Android (usando `MessageDigest`) con el bcrypt en el servidor (usando `flask-bcrypt`) requirió asegurarse de que ambos lados usaran la misma codificación (UTF-8) y el mismo formato de salida (hexadecimal lowercase).

3. **NavigationDrawer con Material3** — Integrar el `DrawerLayout` con la `Toolbar` en un tema `NoActionBar` requirió configurar manualmente el `ActionBarDrawerToggle` y el `setSupportActionBar`, ya que el tema no provee barra de acción automáticamente.

4. **Gestión del ciclo de vida en Android** — Garantizar que el encabezado del NavigationDrawer se actualizara correctamente al volver de otras Activities (método `onResume`) evitó que se mostraran datos obsoletos del usuario.

5. **Compatibilidad de SQLite con múltiples modelos** — Al evolucionar el esquema de la base de datos (de `username` a `nombre + email`), fue necesario usar un nombre de base de datos diferente (`tareas_app.db` vs `users.db`) para evitar conflictos de esquema con la versión anterior.

### 3.2 Logros Obtenidos

- ✅ Backend REST completamente funcional con Docker Compose, levantado con un solo comando.
- ✅ CRUD completo de tareas con autenticación por token en todos los endpoints.
- ✅ Seguridad en dos capas: SHA-256 (cliente) + bcrypt (servidor) para las contraseñas.
- ✅ Protección anti-robo de sesión mediante binding de IP y User-Agent.
- ✅ Interfaz Android con NavigationDrawer funcional y Material Design coherente con la identidad visual del proyecto.
- ✅ Manejo de errores de red con mensajes amigables al usuario (sin crasheos).
- ✅ Lista de tareas con etiquetas de estado coloreadas dinámicamente.

---

## 4. Bibliografía

Grinberg, M. (2018). *Flask Web Development: Developing Web Applications with Python* (2a ed.). O'Reilly Media. ISBN 978-1491991732.

Google LLC. (2024). *Android Developers Documentation: RecyclerView, DrawerLayout, Navigation*. Recuperado de https://developer.android.com/guide

Square, Inc. (2023). *Retrofit: A type-safe HTTP client for Android and Java* (versión 2.9.0). GitHub. Recuperado de https://github.com/square/retrofit

Docker, Inc. (2024). *Docker Documentation: Compose file reference*. Recuperado de https://docs.docker.com/compose/

OWASP Foundation. (2023). *OWASP Top Ten 2021: A07 Identification and Authentication Failures*. Recuperado de https://owasp.org/www-project-top-ten/

Passlib Contributors. (2023). *bcrypt: Modern password hashing for your software and your servers*. Recuperado de https://pypi.org/project/bcrypt/
