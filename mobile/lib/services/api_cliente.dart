import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';

class ApiError implements Exception {
  final String message;
  ApiError(this.message);
  @override
  String toString() => message;
}

class ApiCliente {
  ApiCliente({http.Client? client}) : _client = client ?? http.Client();
  final http.Client _client;
  bool _escribiendo = false;
  static String get urlPredeterminada => kIsWeb || defaultTargetPlatform != TargetPlatform.android ? 'http://localhost:8080/api' : 'http://10.0.2.2:8080/api';
  String baseUrl = urlPredeterminada;
  Map<String, dynamic>? usuario;

  Future<void> cargarConfiguracion() async {
    final prefs = await SharedPreferences.getInstance();
    baseUrl = prefs.getString('api_url') ?? urlPredeterminada;
  }

  Future<void> configurarUrl(String valor) async {
    var u = valor.trim().replaceAll(RegExp(r'/+$'), '');
    final uri = Uri.tryParse(u);
    if (uri == null || !['http','https'].contains(uri.scheme) || uri.host.isEmpty || uri.hasQuery || uri.hasFragment || uri.userInfo.isNotEmpty) {
      throw ApiError('Ingresá una URL que comience con http:// o https://');
    }
    if (!u.endsWith('/api')) u = '$u/api';
    usuario = null;
    baseUrl = u;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('api_url', u);
  }

  Map<String,String> get headers => {if (usuario?['token'] != null) 'Authorization': 'Bearer ${usuario!['token']}'};
  Uri _uri(String path) => Uri.parse('$baseUrl$path');
  Future<dynamic> request(String metodo, String path, [Map<String, dynamic>? data]) async {
    final escritura = metodo != 'GET';
    if (escritura && _escribiendo) throw ApiError('Hay una operación guardándose. Esperá el resultado antes de volver a registrar.');
    if (escritura) _escribiendo = true;
    try {
      final headers = <String, String>{...this.headers, if (data != null) 'Content-Type': 'application/json; charset=utf-8'};
      final body = data == null ? null : jsonEncode(data);
      final uri = _uri(path);
      late final http.Response res;
      switch (metodo) {
        case 'POST': res = await _client.post(uri, headers: headers, body: body).timeout(const Duration(seconds: 22)); break;
        case 'PUT': res = await _client.put(uri, headers: headers, body: body).timeout(const Duration(seconds: 22)); break;
        case 'DELETE': res = await _client.delete(uri, headers: headers).timeout(const Duration(seconds: 22)); break;
        default: res = await _client.get(uri, headers: headers).timeout(const Duration(seconds: 22));
      }
      if (res.statusCode < 200 || res.statusCode >= 300) {
        String detail = res.body;
        try {
          final parsed = jsonDecode(utf8.decode(res.bodyBytes));
          if (parsed is Map) detail = (parsed['detail'] ?? parsed['message'] ?? parsed['error'] ?? parsed['title'] ?? detail).toString();
        } catch (_) {}
        if (res.statusCode == 401) detail = path == '/auth/login' ? 'Usuario o contraseña incorrectos.' : 'La sesión venció. Cerrá sesión e ingresá nuevamente.';
        throw ApiError('Error ${res.statusCode}: $detail');
      }
      if (res.body.trim().isEmpty) return null;
      return jsonDecode(utf8.decode(res.bodyBytes));
    } on ApiError { rethrow; }
    catch (e) { debugPrint('Error de comunicación: ${e.runtimeType}'); throw ApiError('No se pudo conectar con el sistema. Revisá que esté iniciado.${escritura ? ' Antes de reintentar, actualizá la lista para verificar si se guardó.' : ''}'); } finally { if(escritura) _escribiendo=false; }
  }

  Future<List<Map<String, dynamic>>> listar(String resource) async {
    final result = await request('GET', '/$resource');
    if (result is! List) throw ApiError('La respuesta de $resource no es una lista.');
    return result.whereType<Map>().map((x) => Map<String, dynamic>.from(x)).toList();
  }
  Future<Map<String, dynamic>> login(String identificador, String clave) async {
    final result = await request('POST', '/auth/login', {'usuario': identificador, 'password': clave});
    usuario = Map<String, dynamic>.from(result as Map);
    return usuario!;
  }
  Future<void> cerrarSesion() async {
    try { if (usuario != null) await request('POST', '/auth/logout'); } catch (_) {} finally { usuario = null; }
  }
  Future<Map<String, dynamic>> crear(String r, Map<String, dynamic> data) async => Map<String, dynamic>.from(await request('POST', '/$r', data) as Map);
  Future<Map<String, dynamic>> editar(String r, int id, Map<String, dynamic> data) async => Map<String, dynamic>.from(await request('PUT', '/$r/$id', data) as Map);
  Future<void> borrar(String r, int id) async { await request('DELETE', '/$r/$id'); }
  Future<Map<String, dynamic>> operacion(String path, Map<String, dynamic> data) async => Map<String, dynamic>.from(await request('POST', path, data) as Map);
  int get idUsuario => (usuario?['idUsuario'] as num?)?.toInt() ?? 0;
  String get rol => '${usuario?['rol'] ?? 'CONSULTA'}'.toUpperCase();
  bool get lectura => rol == 'CONSULTA';
  bool get admin => rol == 'ADMINISTRADOR';
  bool get inventario => admin || rol == 'RESPONSABLE_INVENTARIO';
  bool get operativo => admin || inventario || rol == 'USUARIO_OPERATIVO';
}

String texto(dynamic x) => x == null ? '' : x.toString();
int entero(dynamic x) => x is num ? x.toInt() : int.tryParse(texto(x)) ?? 0;
String fechaCorta(dynamic raw) {
  if (raw == null || texto(raw).isEmpty) return '—';
  final parsed = DateTime.tryParse(texto(raw));
  if (parsed == null) return texto(raw);
  String two(int i) => i.toString().padLeft(2, '0');
  final hasTime = texto(raw).contains('T') || texto(raw).contains(' ');
  return '${two(parsed.day)}/${two(parsed.month)}/${parsed.year}${hasTime ? ' · ${two(parsed.hour)}:${two(parsed.minute)}' : ''}';
}
Map<String, dynamic> mapa(dynamic obj) => obj is Map ? Map<String, dynamic>.from(obj) : <String, dynamic>{};
String nombreArticulo(Map<String, dynamic> a) => texto(a['descripcion'] ?? a['nombre']);
String nombreTercero(Map<String, dynamic> a) => texto(a['nombreCompleto'] ?? a['nombre']);
