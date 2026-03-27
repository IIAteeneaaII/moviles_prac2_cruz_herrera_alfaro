"""
Backend REST dockerizado para la aplicación de gestión de tareas.
Práctica 2 — Desarrollo de Aplicaciones Móviles Nativas
Instituto Politécnico Nacional — ESCOM

Autores : Arely Amairani Cruz Rodríguez, Hugo Herrera Pelcastre y Alfaro
Docente : Gabriel Hurtado Avilés
Fecha   : 27 de marzo de 2026
"""

import secrets
import functools
from datetime import datetime, timedelta

from flask import Flask, request, jsonify, g
from flask_sqlalchemy import SQLAlchemy
from flask_bcrypt import Bcrypt
from flask_cors import CORS

# ==================== CONFIGURACIÓN ====================

app = Flask(__name__)
CORS(app)

# Usamos un nombre de BD diferente para evitar conflicto con la versión anterior
app.config['SQLALCHEMY_DATABASE_URI'] = 'sqlite:///tareas_app.db'
app.config['SQLALCHEMY_TRACK_MODIFICATIONS'] = False
app.config['SECRET_KEY'] = 'clave_secreta_escom_ipn_2026_muy_segura'

db     = SQLAlchemy(app)
bcrypt = Bcrypt(app)


# ==================== MODELOS ====================

class Usuario(db.Model):
    """
    Modelo de usuario con nombre completo, email y contraseña
    encriptada con bcrypt (además del hash SHA-256 del cliente).
    """
    __tablename__ = 'usuarios'

    id         = db.Column(db.Integer, primary_key=True)
    nombre     = db.Column(db.String(100), nullable=False)
    email      = db.Column(db.String(120), unique=True, nullable=False)
    password   = db.Column(db.String(200), nullable=False)
    created_at = db.Column(db.DateTime, default=datetime.utcnow)

    tareas   = db.relationship('Tarea',  backref='usuario', lazy=True,
                               cascade='all, delete-orphan')
    sesiones = db.relationship('Sesion', backref='usuario', lazy=True,
                               cascade='all, delete-orphan')


class Sesion(db.Model):
    """
    Gestión segura de sesiones con token de alta entropía.
    Protección contra robo de sesión mediante binding de IP y User-Agent.
    """
    __tablename__ = 'sesiones'

    id         = db.Column(db.Integer, primary_key=True)
    token      = db.Column(db.String(200), unique=True, nullable=False)
    usuario_id = db.Column(db.Integer, db.ForeignKey('usuarios.id'), nullable=False)
    ip         = db.Column(db.String(50),  nullable=False)
    user_agent = db.Column(db.String(400), nullable=False)
    expires_at = db.Column(db.DateTime,    nullable=False)
    created_at = db.Column(db.DateTime, default=datetime.utcnow)


class Tarea(db.Model):
    """
    Modelo de tarea perteneciente a un usuario.
    Estados válidos: pendiente | en_progreso | completada
    """
    __tablename__ = 'tareas'

    id          = db.Column(db.Integer, primary_key=True)
    titulo      = db.Column(db.String(200), nullable=False)
    descripcion = db.Column(db.Text, default='')
    estado      = db.Column(db.String(20), default='pendiente')
    usuario_id  = db.Column(db.Integer, db.ForeignKey('usuarios.id'), nullable=False)
    created_at  = db.Column(db.DateTime, default=datetime.utcnow)
    updated_at  = db.Column(db.DateTime, default=datetime.utcnow,
                            onupdate=datetime.utcnow)


# Crear tablas al arrancar (no destruye datos existentes)
with app.app_context():
    db.create_all()
    print("✅ Base de datos lista.")


# ==================== MIDDLEWARE DE AUTENTICACIÓN ====================

def token_requerido(f):
    """
    Decorador de autenticación.
    Verifica que el token exista, no haya expirado y que la IP/User-Agent
    coincidan con los del momento del login (anti-hijacking).
    """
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
            return jsonify({'error': 'Token expirado, inicia sesión nuevamente'}), 401

        # Protección anti-robo de sesión
        if sesion.ip != ip_cliente or sesion.user_agent != user_agent:
            db.session.delete(sesion)
            db.session.commit()
            return jsonify({'error': 'Sesión inválida: posible robo de sesión detectado'}), 401

        g.usuario = sesion.usuario
        return f(*args, **kwargs)

    return decorated


# ==================== ESTADO DEL SERVIDOR ====================

@app.route('/', methods=['GET'])
def get_status():
    """Verifica que el servidor esté activo."""
    return jsonify({"message": "API de Tareas ESCOM-IPN activa", "version": "2.0"}), 200


# ==================== AUTENTICACIÓN ====================

@app.route('/auth/register', methods=['POST'])
def register():
    """
    POST /auth/register
    Registra un nuevo usuario. La contraseña llega pre-hasheada con SHA-256
    desde el cliente y se vuelve a encriptar con bcrypt en el servidor.
    """
    data     = request.get_json() or {}
    nombre   = data.get('nombre', '').strip()
    email    = data.get('email',  '').strip().lower()
    password = data.get('password', '')

    if not nombre or not email or not password:
        return jsonify({'error': 'Nombre, email y contraseña son requeridos'}), 400

    if len(password) < 6:
        return jsonify({'error': 'La contraseña debe tener al menos 6 caracteres'}), 400

    if Usuario.query.filter_by(email=email).first():
        return jsonify({'error': 'El email ya está registrado'}), 409

    # Segunda capa de encriptación: bcrypt sobre el hash SHA-256 del cliente
    password_hash = bcrypt.generate_password_hash(password).decode('utf-8')

    nuevo_usuario = Usuario(nombre=nombre, email=email, password=password_hash)
    db.session.add(nuevo_usuario)
    db.session.commit()

    return jsonify({
        'mensaje': 'Usuario registrado exitosamente',
        'usuario': {
            'id':     nuevo_usuario.id,
            'nombre': nuevo_usuario.nombre,
            'email':  nuevo_usuario.email
        }
    }), 201


@app.route('/auth/login', methods=['POST'])
def login():
    """
    POST /auth/login
    Verifica credenciales y retorna un token de sesión de 64 caracteres
    vinculado a la IP y User-Agent para prevenir robo de sesión.
    """
    data     = request.get_json() or {}
    email    = data.get('email',    '').strip().lower()
    password = data.get('password', '')

    if not email or not password:
        return jsonify({'error': 'Email y contraseña son requeridos'}), 400

    usuario = Usuario.query.filter_by(email=email).first()

    if not usuario or not bcrypt.check_password_hash(usuario.password, password):
        return jsonify({'error': 'Credenciales inválidas'}), 401

    # Una sesión activa por usuario (cierra las anteriores)
    Sesion.query.filter_by(usuario_id=usuario.id).delete()

    # Token de alta entropía: 32 bytes = 64 chars hexadecimales
    token      = secrets.token_hex(32)
    ip_cliente = request.remote_addr
    user_agent = request.headers.get('User-Agent', '')
    expires_at = datetime.utcnow() + timedelta(hours=24)

    nueva_sesion = Sesion(
        token      = token,
        usuario_id = usuario.id,
        ip         = ip_cliente,
        user_agent = user_agent,
        expires_at = expires_at
    )
    db.session.add(nueva_sesion)
    db.session.commit()

    return jsonify({
        'mensaje': 'Inicio de sesión exitoso',
        'token':   token,
        'usuario': {
            'id':     usuario.id,
            'nombre': usuario.nombre,
            'email':  usuario.email
        }
    }), 200


@app.route('/auth/logout', methods=['POST'])
@token_requerido
def logout():
    """
    POST /auth/logout
    Invalida el token activo eliminándolo de la base de datos.
    """
    token = request.headers.get('Authorization', '').split(' ', 1)[1]
    Sesion.query.filter_by(token=token).delete()
    db.session.commit()
    return jsonify({'mensaje': 'Sesión cerrada exitosamente'}), 200


# ==================== CRUD DE TAREAS ====================

@app.route('/tareas', methods=['GET'])
@token_requerido
def get_tareas():
    """GET /tareas — Lista todas las tareas del usuario autenticado."""
    tareas = Tarea.query.filter_by(usuario_id=g.usuario.id)\
                        .order_by(Tarea.created_at.desc()).all()
    return jsonify({
        'tareas': [{
            'id':          t.id,
            'titulo':      t.titulo,
            'descripcion': t.descripcion,
            'estado':      t.estado,
            'usuario_id':  t.usuario_id,
            'created_at':  t.created_at.isoformat(),
            'updated_at':  t.updated_at.isoformat()
        } for t in tareas]
    }), 200


@app.route('/tareas/<int:id>', methods=['GET'])
@token_requerido
def get_tarea(id):
    """GET /tareas/{id} — Devuelve una tarea específica del usuario."""
    tarea = Tarea.query.filter_by(id=id, usuario_id=g.usuario.id).first()
    if not tarea:
        return jsonify({'error': 'Tarea no encontrada'}), 404

    return jsonify({'tarea': {
        'id':          tarea.id,
        'titulo':      tarea.titulo,
        'descripcion': tarea.descripcion,
        'estado':      tarea.estado,
        'usuario_id':  tarea.usuario_id,
        'created_at':  tarea.created_at.isoformat(),
        'updated_at':  tarea.updated_at.isoformat()
    }}), 200


@app.route('/tareas', methods=['POST'])
@token_requerido
def create_tarea():
    """POST /tareas — Crea una nueva tarea. Campo 'titulo' requerido."""
    data        = request.get_json() or {}
    titulo      = data.get('titulo',      '').strip()
    descripcion = data.get('descripcion', '').strip()
    estado      = data.get('estado',      'pendiente')

    if not titulo:
        return jsonify({'error': 'El título es requerido'}), 400

    estados_validos = ['pendiente', 'en_progreso', 'completada']
    if estado not in estados_validos:
        return jsonify({'error': f'Estado inválido. Válidos: {", ".join(estados_validos)}'}), 400

    nueva = Tarea(titulo=titulo, descripcion=descripcion,
                  estado=estado, usuario_id=g.usuario.id)
    db.session.add(nueva)
    db.session.commit()

    return jsonify({
        'mensaje': 'Tarea creada exitosamente',
        'tarea': {
            'id':          nueva.id,
            'titulo':      nueva.titulo,
            'descripcion': nueva.descripcion,
            'estado':      nueva.estado,
            'usuario_id':  nueva.usuario_id,
            'created_at':  nueva.created_at.isoformat(),
            'updated_at':  nueva.updated_at.isoformat()
        }
    }), 201


@app.route('/tareas/<int:id>', methods=['PUT'])
@token_requerido
def update_tarea(id):
    """PUT /tareas/{id} — Actualiza una tarea existente del usuario."""
    tarea = Tarea.query.filter_by(id=id, usuario_id=g.usuario.id).first()
    if not tarea:
        return jsonify({'error': 'Tarea no encontrada'}), 404

    data        = request.get_json() or {}
    titulo      = data.get('titulo',      '').strip()
    descripcion = data.get('descripcion', None)
    estado      = data.get('estado',      '').strip()

    if titulo:
        tarea.titulo = titulo
    if descripcion is not None:
        tarea.descripcion = descripcion
    if estado:
        estados_validos = ['pendiente', 'en_progreso', 'completada']
        if estado not in estados_validos:
            return jsonify({'error': f'Estado inválido. Válidos: {", ".join(estados_validos)}'}), 400
        tarea.estado = estado

    tarea.updated_at = datetime.utcnow()
    db.session.commit()

    return jsonify({
        'mensaje': 'Tarea actualizada exitosamente',
        'tarea': {
            'id':          tarea.id,
            'titulo':      tarea.titulo,
            'descripcion': tarea.descripcion,
            'estado':      tarea.estado,
            'usuario_id':  tarea.usuario_id,
            'created_at':  tarea.created_at.isoformat(),
            'updated_at':  tarea.updated_at.isoformat()
        }
    }), 200


@app.route('/tareas/<int:id>', methods=['DELETE'])
@token_requerido
def delete_tarea(id):
    """DELETE /tareas/{id} — Elimina una tarea del usuario autenticado."""
    tarea = Tarea.query.filter_by(id=id, usuario_id=g.usuario.id).first()
    if not tarea:
        return jsonify({'error': 'Tarea no encontrada'}), 404

    db.session.delete(tarea)
    db.session.commit()
    return jsonify({'mensaje': 'Tarea eliminada exitosamente'}), 200


if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000, debug=True)
