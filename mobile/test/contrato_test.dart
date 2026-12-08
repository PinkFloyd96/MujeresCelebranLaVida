import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:mujeres_celebran_la_vida/main.dart' as app;
import 'package:mujeres_celebran_la_vida/services/api_cliente.dart';

void main(){
  test('código correlativo respeta códigos existentes',(){expect(app.sugerirCodigo([{'codigoInventario':'ART-0004'},{'codigoInventario':'CUSTOM'},{'codigoInventario':'ART-0012'}]),'ART-0013');});
  test('período incluye los extremos del calendario',(){final p=DateTimeRange(start:DateTime(2026,11,12),end:DateTime(2026,11,20));expect(app.enPeriodo('2026-11-12T00:00:00',p),true);expect(app.enPeriodo('2026-11-20T23:59:59',p),true);expect(app.enPeriodo('2026-11-21T00:00:00',p),false);});
  test('stock mínimo y cantidades se calculan por estado',(){expect(app.stockBajo({'stockMinimo':3,'cantidadDisponible':3}),true);expect(app.stockBajo({'stockMinimo':0,'cantidadDisponible':0}),false);expect(app.agrupar([{'estado':'PRESTADO','cantidad':3},{'estado':'PRESTADO','cantidad':2},{'estado':'DISPONIBLE','cantidad':7}],(a)=>texto(a['estado'])),{'PRESTADO':5,'DISPONIBLE':7});});
  test('login y devolución parcial coinciden con el contrato HTTP',()async{final c=ApiCliente(client:MockClient((r)async{final body=jsonDecode(r.body) as Map;if(r.url.path.endsWith('/auth/login')){expect(body,{'usuario':'admin','password':'test-pass'});return http.Response(jsonEncode({'idUsuario':1,'rol':'ADMINISTRADOR','token':'token-prueba'}),200);}expect(r.url.path,'/api/prestamos/5/devolucion');expect(r.headers['authorization'],'Bearer token-prueba');expect(body['cantidad'],3);return http.Response(jsonEncode({'cantidadPendiente':7}),200);}));c.baseUrl='http://localhost:8080/api';await c.login('admin','test-pass');expect(c.admin,true);final r=await c.operacion('/prestamos/5/devolucion',{'idUsuario':1,'cantidad':3});expect(r['cantidadPendiente'],7);});
  test('rol Consulta no habilita altas ni operaciones',(){final c=ApiCliente();c.usuario={'rol':'CONSULTA','idUsuario':2};expect(c.lectura,true);expect(c.inventario,false);expect(c.operativo,false);expect(c.admin,false);});
  test('un rechazo de stock muestra el detalle del servidor',()async{final c=ApiCliente(client:MockClient((_)async=>http.Response(jsonEncode({'detail':'Stock insuficiente'}),409)));await expectLater(c.crear('prestamos',{'cantidad':100}),throwsA(isA<ApiError>().having((e)=>e.message,'mensaje',contains('Stock insuficiente'))));});
}
