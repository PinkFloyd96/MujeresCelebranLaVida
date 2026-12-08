import 'dart:convert';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:pdf/widgets.dart' as pw;
import 'package:printing/printing.dart';
import 'package:share_plus/share_plus.dart';
import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'services/api_cliente.dart';
part 'formularios.dart';
part 'reportes.dart';

final api = ApiCliente();
const vino = Color(0xFF82375A);
const violeta = Color(0xFF5E365C);
const fondo = Color(0xFFF8F5F7);

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await api.cargarConfiguracion();
  runApp(const ONGApp());
}

class ONGApp extends StatelessWidget {
  const ONGApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'Mujeres Celebran la Vida', debugShowCheckedModeBanner: false,
    locale: const Locale('es'), supportedLocales: const [Locale('es'), Locale('en')],
    localizationsDelegates: GlobalMaterialLocalizations.delegates,
    theme: ThemeData(useMaterial3: true, colorScheme: ColorScheme.fromSeed(seedColor: vino),
      scaffoldBackgroundColor: fondo, appBarTheme: const AppBarTheme(backgroundColor: Colors.white),
      inputDecorationTheme: InputDecorationTheme(border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)), isDense: true),
      cardColor: Colors.white),
    home: const LoginScreen(),
  );
}

void aviso(BuildContext context, String message, {bool error = false}) {
  if (!context.mounted) return;
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message), backgroundColor: error ? Colors.red.shade800 : violeta));
}

Future<bool> confirmar(BuildContext context, String titulo, String detalle) async =>
  await showDialog<bool>(context: context, builder: (c) => AlertDialog(title: Text(titulo), content: Text(detalle), actions: [
    TextButton(onPressed: () => Navigator.pop(c, false), child: const Text('Cancelar')),
    FilledButton(onPressed: () => Navigator.pop(c, true), child: const Text('Confirmar')),
  ])) ?? false;

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key});
  @override State<LoginScreen> createState() => _LoginScreenState();
}
class _LoginScreenState extends State<LoginScreen> {
  final user = TextEditingController(), pass = TextEditingController();
  bool busy = false;
  @override void dispose() { user.dispose(); pass.dispose(); super.dispose(); }
  Future<void> entrar() async {
    if (busy) return;
    if (user.text.trim().isEmpty || pass.text.isEmpty) { aviso(context, 'Ingresá tu usuario y contraseña.', error: true); return; }
    setState(() => busy = true);
    try {
      await api.login(user.text.trim(), pass.text);
      if (!mounted) return;
      Navigator.pushReplacement(context, MaterialPageRoute(builder: (_) => const HomeScreen()));
    } catch (e) { aviso(context, '$e', error: true); }
    finally { if (mounted) setState(() => busy = false); }
  }
  Future<void> servidor() async {
    final ctrl = TextEditingController(text: api.baseUrl);
    final ok = await showDialog<bool>(context: context, builder: (c) => AlertDialog(
      title: const Text('Conexión con la API'),
      content: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
        const Text('Chrome en esta PC: http://localhost:8080/api. Teléfono: IP de la PC en la misma red. Emulador Android: http://10.0.2.2:8080/api.'),
        const SizedBox(height: 16), TextField(controller: ctrl, keyboardType: TextInputType.url, decoration: const InputDecoration(labelText: 'URL de la API', hintText: 'http://192.168.1.10:8080/api')),
      ]), actions: [TextButton(onPressed: () => Navigator.pop(c, false), child: const Text('Cancelar')),
        FilledButton(onPressed: () => Navigator.pop(c, true), child: const Text('Guardar'))]));
    if (ok == true) { try { await api.configurarUrl(ctrl.text); if (mounted) { setState(() {}); aviso(context, 'Dirección guardada.'); } } catch(e) { if(mounted) aviso(context, '$e', error:true); } }
    Future.delayed(const Duration(milliseconds: 400), ctrl.dispose);
  }
  @override Widget build(BuildContext context) => Scaffold(body: SafeArea(child: Center(child: SingleChildScrollView(padding: const EdgeInsets.all(28), child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 420), child: Column(children: [
    Container(padding: const EdgeInsets.all(18), decoration: BoxDecoration(color: vino.withOpacity(.10), borderRadius: BorderRadius.circular(24)), child: Image.asset('assets/logo.png', width: 90, height: 90, fit: BoxFit.contain)),
    const SizedBox(height: 20), const Text('Mujeres Celebran la Vida', textAlign: TextAlign.center, style: TextStyle(fontSize: 26, fontWeight: FontWeight.w800, color: violeta)),
    const SizedBox(height: 8), const Text('Sistema de gestión de donaciones e inventario', textAlign: TextAlign.center),
    const SizedBox(height: 30), TextField(controller: user, decoration: const InputDecoration(labelText: 'Usuario o email', prefixIcon: Icon(Icons.person_outline))),
    const SizedBox(height: 14), TextField(controller: pass, obscureText: true, onSubmitted: (_) => entrar(), decoration: const InputDecoration(labelText: 'Contraseña', prefixIcon: Icon(Icons.lock_outline))),
    const SizedBox(height: 22), SizedBox(width: double.infinity, height: 48, child: FilledButton(onPressed: busy ? null : entrar, child: busy ? const CircularProgressIndicator(color: Colors.white) : const Text('Iniciar sesión'))),
    const SizedBox(height: 16), TextButton.icon(onPressed: servidor, icon: const Icon(Icons.settings_ethernet), label: const Text('Configurar conexión al servidor')),
    Text(api.baseUrl, textAlign: TextAlign.center, style: const TextStyle(fontSize: 11, color: Colors.grey)),
  ]))))));
}

class Seccion {
  final String nombre, recurso;
  final IconData icono;
  const Seccion(this.nombre, this.recurso, this.icono);
}
const secciones = <Seccion>[
  Seccion('Inicio', 'inicio', Icons.dashboard_outlined),
  Seccion('Inventario', 'articulos', Icons.inventory_2_outlined),
  Seccion('Donaciones', 'donaciones', Icons.volunteer_activism_outlined),
  Seccion('Préstamos', 'prestamos', Icons.handshake_outlined),
  Seccion('Devoluciones', 'devoluciones', Icons.assignment_return_outlined),
  Seccion('Entregas', 'entregas', Icons.local_shipping_outlined),
  Seccion('Reservas', 'reservas', Icons.bookmark_border),
  Seccion('Historial', 'historial', Icons.history),
  Seccion('Terceros', 'entidades', Icons.people_outline),
  Seccion('Categorías', 'categorias', Icons.category_outlined),
  Seccion('Ubicaciones', 'ubicaciones', Icons.place_outlined),
  Seccion('Usuarios', 'usuarios', Icons.manage_accounts_outlined),
  Seccion('Reportes', 'reportes', Icons.bar_chart_outlined),
];

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});
  @override State<HomeScreen> createState() => _HomeScreenState();
}
class _HomeScreenState extends State<HomeScreen> {
  String activo = 'inicio';
  int revision = 0;
  bool habilitado(String recurso) => recurso != 'usuarios' || api.admin;
  void navegar(String recurso) { if (!habilitado(recurso)) return; setState(() { activo = recurso; revision++; }); }
  @override Widget build(BuildContext context) {
    final ancho = MediaQuery.sizeOf(context).width;
    final anchoGrande = ancho >= 850;
    final seccion = secciones.firstWhere((x) => x.recurso == activo);
    final principales=['inicio','articulos','prestamos','historial','reportes'];
    final menu = Column(children: [
      const SizedBox(height: 16), const CircleAvatar(radius: 28, backgroundColor: Color(0xFFF3E2EC), child: Icon(Icons.favorite, color: vino, size: 30)),
      const SizedBox(height: 8), const Text('Mujeres Celebran la Vida', textAlign: TextAlign.center, style: TextStyle(fontWeight: FontWeight.w800, color: violeta)),
      Padding(padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8), child: Text('${api.usuario?['nombre'] ?? ''} · ${api.rol.replaceAll('_', ' ')}', textAlign: TextAlign.center, style: const TextStyle(fontSize: 12))),
      const Divider(),
      Expanded(child: ListView(children: secciones.where((s) => habilitado(s.recurso)).map((s) => ListTile(
        selected: activo == s.recurso, selectedTileColor: vino.withOpacity(.09), leading: Icon(s.icono),
        title: Text(s.nombre), onTap: () { navegar(s.recurso); if (!anchoGrande) Navigator.pop(context); },
      )).toList())),
      ListTile(leading: const Icon(Icons.logout), title: const Text('Cerrar sesión'), onTap: () async { await api.cerrarSesion(); if (context.mounted) Navigator.pushAndRemoveUntil(context, MaterialPageRoute(builder: (_) => const LoginScreen()), (_) => false); }),
      const SizedBox(height: 12),
    ]);
    return Scaffold(
      drawer: anchoGrande ? null : Drawer(child: SafeArea(child: menu)),
      appBar: AppBar(title: Text(seccion.nombre), actions: [IconButton(tooltip: 'Actualizar', onPressed: () => setState(() => revision++), icon: const Icon(Icons.refresh)), const SizedBox(width: 8)]),
      bottomNavigationBar: anchoGrande ? null : NavigationBar(height:70,labelBehavior:NavigationDestinationLabelBehavior.onlyShowSelected,selectedIndex:principales.contains(activo)?principales.indexOf(activo):0,onDestinationSelected:(i)=>navegar(principales[i]),destinations:const [NavigationDestination(icon:Icon(Icons.home_outlined),label:'Inicio'),NavigationDestination(icon:Icon(Icons.inventory_2_outlined),label:'Stock'),NavigationDestination(icon:Icon(Icons.handshake_outlined),label:'Préstamos'),NavigationDestination(icon:Icon(Icons.history),label:'Historial'),NavigationDestination(icon:Icon(Icons.bar_chart),label:'Reportes')]),
      body: Row(children: [
        if (anchoGrande) SizedBox(width: 245, child: ColoredBox(color: Colors.white, child: SafeArea(child: menu))),
        Expanded(child: KeyedSubtree(key: ValueKey('$activo-$revision'), child: _contenido())),
      ]),
    );
  }
  Widget _contenido() {
    if (activo == 'inicio') return Dashboard(navegar: navegar);
    if (activo == 'reportes') return Reportes(navegar: navegar);
    if (activo == 'articulos') return Articulos(navegar: navegar);
    if (activo == 'historial') return Historial(navegar: navegar);
    if (activo == 'devoluciones') return const PantallaDevoluciones();
    return Listado(recurso: activo, navegar: navegar);
  }
}

class Dashboard extends StatefulWidget {
  final void Function(String) navegar;
  const Dashboard({super.key,required this.navegar});
  @override State<Dashboard> createState()=>_DashboardState();
}
class _DashboardState extends State<Dashboard>{
  late final futuro=Future.wait(['articulos','stock','prestamos','donaciones','entregas','reservas'].map(api.listar));
  @override Widget build(BuildContext context)=>FutureBuilder<List<List<Map<String,dynamic>>>>(future:futuro,builder:(c,snap){
    if(!snap.hasData)return estadoFuturo(snap);
    final x=snap.data!;final st=agrupar(x[1],(a)=>texto(a['estado']));
    final bajos=x[0].where(stockBajo).toList();final vencidos=x[2].where(vencido).toList();
    final tiles=< (String,String,IconData,String)>[
      ('${x[0].length}','Artículos',Icons.inventory_2_outlined,'articulos'),
      ('${st['DISPONIBLE']??0}','Disponibles',Icons.check_circle_outline,'articulos'),
      ('${st['PRESTADO']??0}','Prestados',Icons.handshake_outlined,'prestamos'),
      ('${st['RESERVADO']??0}','Reservados',Icons.bookmark_border,'reservas'),
      ('${st['REPARACION']??0}','En reparación',Icons.build_outlined,'articulos'),
      ('${vencidos.length}','Préstamos vencidos',Icons.warning_amber,'prestamos'),
      ('${x[3].length}','Donaciones',Icons.volunteer_activism_outlined,'donaciones'),
      ('${x[4].length}','Entregas',Icons.local_shipping_outlined,'entregas')];
    return ListView(padding:const EdgeInsets.all(16),children:[
      Text('Hola, ${api.usuario?['nombre']??''}',style:Theme.of(context).textTheme.headlineSmall),
      const Text('Resumen del inventario y las operaciones'),const SizedBox(height:16),
      if(api.operativo) ...[const Text('Registrar una operación',style:TextStyle(fontWeight:FontWeight.bold,fontSize:18)),const SizedBox(height:8),Wrap(spacing:8,runSpacing:8,children:[
        if(api.inventario) FilledButton.icon(onPressed:()async{if(await registrarDonacion(context))widget.navegar('donaciones');},icon:const Icon(Icons.volunteer_activism_outlined),label:const Text('Donación')),
        if(api.inventario) OutlinedButton.icon(onPressed:()async{if(await formularioArticulo(context))widget.navegar('articulos');},icon:const Icon(Icons.add),label:const Text('Artículo')),
        for(final r in ['prestamos','entregas','reservas']) OutlinedButton.icon(onPressed:()async{if(await registrarOperacion(context,r))widget.navegar(r);},icon:Icon(secciones.firstWhere((s)=>s.recurso==r).icono),label:Text(r=='prestamos'?'Préstamo':r=='entregas'?'Entrega':'Reserva')),
        OutlinedButton.icon(onPressed:()=>widget.navegar('devoluciones'),icon:const Icon(Icons.assignment_return_outlined),label:const Text('Devolución'))]),const SizedBox(height:20)],
      LayoutBuilder(builder:(c,b)=>GridView.builder(shrinkWrap:true,physics:const NeverScrollableScrollPhysics(),itemCount:tiles.length,gridDelegate:SliverGridDelegateWithFixedCrossAxisCount(crossAxisCount:b.maxWidth>=1000?4:b.maxWidth>=550?3:2,mainAxisExtent:135,mainAxisSpacing:8,crossAxisSpacing:8),itemBuilder:(c,i){final t=tiles[i];return Card(child:InkWell(onTap:()=>widget.navegar(t.$4),borderRadius:BorderRadius.circular(16),child:Padding(padding:const EdgeInsets.all(12),child:Column(crossAxisAlignment:CrossAxisAlignment.start,mainAxisAlignment:MainAxisAlignment.center,children:[Icon(t.$3,color:vino),Text(t.$1,style:const TextStyle(fontSize:28,fontWeight:FontWeight.bold)),Flexible(child:Text(t.$2))]))));})),
      const SizedBox(height:20),Text('Alertas (${bajos.length+vencidos.length})',style:Theme.of(context).textTheme.titleLarge),
      if(bajos.isEmpty&&vencidos.isEmpty)const Card(child:ListTile(leading:Icon(Icons.check_circle_outline),title:Text('Sin alertas de stock ni vencimientos'))),
      for(final a in bajos.take(8)) Card(child:ListTile(leading:const Icon(Icons.warning_amber,color:Colors.orange),title:Text(nombreArticulo(a)),subtitle:Text('Stock mínimo: ${a['stockMinimo']} · Disponible: ${a['cantidadDisponible']}'),onTap:()=>abrirArticulo(context,entero(a['idArticulo'])))),
      for(final p in vencidos.take(8))Card(child:ListTile(leading:const Icon(Icons.schedule,color:Colors.red),title:Text(nombreArticulo(mapa(p['articulo']))),subtitle:Text('${nombreTercero(mapa(p['receptor']))} · Vence ${fechaCorta(p['fechaPrevistaDevolucion'])}'),onTap:()=>widget.navegar('devoluciones'))),
    ]);
  });
}
Widget estadoFuturo(AsyncSnapshot<dynamic> snap) => Center(child: Padding(padding: const EdgeInsets.all(24), child: snap.hasError ? Column(mainAxisSize: MainAxisSize.min, children: [const Icon(Icons.wifi_off, size: 42), const SizedBox(height: 10), SelectableText('${snap.error}', textAlign: TextAlign.center)]) : const CircularProgressIndicator()));

class Articulos extends StatefulWidget {
  final void Function(String) navegar;
  const Articulos({super.key, required this.navegar});
  @override State<Articulos> createState() => _ArticulosState();
}
class _ArticulosState extends State<Articulos> {
  late Future<List<Map<String, dynamic>>> futuro;
  String busqueda = ''; String estadoFiltro = ''; String categoriaFiltro = ''; String ubicacionFiltro = '';
  @override void initState() { super.initState(); actualizar(); }
  void actualizar() { if (mounted) setState(() { futuro = api.listar('articulos'); }); }
  @override Widget build(BuildContext context) => FutureBuilder<List<Map<String, dynamic>>>(future: futuro, builder: (c, snap) {
    if (!snap.hasData) return estadoFuturo(snap);
    final filtrados = snap.data!.where((a) => (estadoFiltro.isEmpty || (estadoFiltro=='DISPONIBLE'?entero(a['cantidadDisponible'])>0:entero(mapa(a['stockPorEstado'])[estadoFiltro])>0 || a['estadoActual']==estadoFiltro)) && (categoriaFiltro.isEmpty || texto(a['idCategoria'])==categoriaFiltro) && (ubicacionFiltro.isEmpty || texto(a['idUbicacion'])==ubicacionFiltro) && ('${a['codigoInventario']} ${nombreArticulo(a)} ${a['estadoActual']} ${a['marca']} ${a['modelo']} ${a['numeroSerie']} ${a['categoriaNombre']} ${a['ubicacionNombre']}').toLowerCase().contains(busqueda.toLowerCase())).toList();
    final cats={for(final a in snap.data!)texto(a['idCategoria']):texto(a['categoriaNombre']??a['idCategoria'])};final ubis={for(final a in snap.data!)texto(a['idUbicacion']):texto(a['ubicacionNombre']??a['idUbicacion'])};
    return Column(children: [
      Padding(padding: const EdgeInsets.all(12), child: Row(children: [Expanded(child: TextField(onChanged: (s) => setState(() => busqueda = s), decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Buscar código, descripción, marca o serie'))),
        if (api.inventario) ...[const SizedBox(width: 8), IconButton.filled(tooltip: 'Agregar artículo', onPressed: () async { final ok = await formularioArticulo(context); if (ok) actualizar(); }, icon: const Icon(Icons.add))]])),
      Padding(padding:const EdgeInsets.fromLTRB(12,0,12,8),child:Wrap(spacing:8,runSpacing:8,children:[filtroLista('Estado',estadoFiltro,{for(final v in ['DISPONIBLE','PRESTADO','RESERVADO','REPARACION','ENTREGADO','BAJA'])v:etiqueta(v)},(v)=>setState(()=>estadoFiltro=v)),filtroLista('Categoría',categoriaFiltro,cats,(v)=>setState(()=>categoriaFiltro=v)),filtroLista('Ubicación',ubicacionFiltro,ubis,(v)=>setState(()=>ubicacionFiltro=v))])),
      Expanded(child: filtrados.isEmpty ? const Center(child: Text('No se encontraron artículos')) : ListView.builder(padding: const EdgeInsets.fromLTRB(12, 0, 12, 20), itemCount: filtrados.length, itemBuilder: (c, i) {
        final a = filtrados[i];
        return Card(child: ListTile(leading: const CircleAvatar(backgroundColor: Color(0xFFF4E7EC), child: Icon(Icons.inventory_2_outlined, color: vino)),
          title: Text(nombreArticulo(a), style: const TextStyle(fontWeight: FontWeight.w700)), subtitle: Text('${a['codigoInventario']} · ${a['categoriaNombre'] ?? ''}\n${a['ubicacionNombre'] ?? ''} · ${etiqueta(texto(a['estadoActual']))}'),
          trailing: Column(mainAxisAlignment: MainAxisAlignment.center, mainAxisSize: MainAxisSize.min, children: [Text('${entero(a['cantidadDisponible'])}', style: const TextStyle(fontSize: 20, fontWeight: FontWeight.bold)), const Text('disponibles', style: TextStyle(fontSize: 10))]),
          onTap: () async { await Navigator.push(context, MaterialPageRoute(builder: (_) => DetalleArticulo(articulo: a))); actualizar(); }));
      })),
    ]);
  });
}

class DetalleArticulo extends StatefulWidget {
  final Map<String, dynamic> articulo;
  const DetalleArticulo({super.key, required this.articulo});
  @override State<DetalleArticulo> createState() => _DetalleArticuloState();
}
class _DetalleArticuloState extends State<DetalleArticulo> {
  late Map<String, dynamic> a; late Future<dynamic> trazabilidad;
  @override void initState() { super.initState(); a = widget.articulo; trazabilidad=api.request('GET','/articulos/${a['idArticulo']}/trazabilidad'); }
  Future<void> recargar() async { try { final result = await api.request('GET', '/articulos/${a['idArticulo']}'); if(mounted) setState(() {a=mapa(result);trazabilidad=api.request('GET','/articulos/${a['idArticulo']}/trazabilidad');}); } catch(e) { if(mounted) aviso(context,'$e',error:true); } }
  @override Widget build(BuildContext context) {
    final ruta = texto(a['fotoUrl'] ?? a['rutaFoto']);
    final fotoUrl = ruta.startsWith('/api/imagenes/articulos/') ? '${api.baseUrl.substring(0, api.baseUrl.length - 4)}$ruta' : '';
    return Scaffold(appBar: AppBar(title: Text(texto(a['codigoInventario']))), body: ListView(padding: const EdgeInsets.all(16), children: [
      Card(child: Padding(padding: const EdgeInsets.all(16), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        if (fotoUrl.isNotEmpty) ClipRRect(borderRadius: BorderRadius.circular(12), child: Image.network(fotoUrl, headers: api.headers, height: 190, width: double.infinity, fit: BoxFit.cover, errorBuilder: (_, __, ___) => const Text('La foto no está disponible desde este dispositivo.'))),
        if (fotoUrl.isEmpty) const Center(child: Padding(padding: EdgeInsets.all(16), child: Icon(Icons.image_outlined, color: Colors.grey, size: 72))),
        Text(nombreArticulo(a), style: const TextStyle(fontSize: 23, fontWeight: FontWeight.bold)),
        const SizedBox(height: 10), Text('Código: ${a['codigoInventario']}'), Text('Tipo de control: ${a['tipoControl'] ?? '—'}'), Text('Condición: ${a['condicion'] ?? '—'}'),
        Text('Marca / modelo: ${a['marca'] ?? '—'} ${a['modelo'] ?? ''}'),
        Text('Categoría: ${a['categoriaNombre'] ?? a['idCategoria'] ?? '—'}'), Text('Ubicación: ${a['ubicacionNombre'] ?? a['idUbicacion'] ?? '—'}'), Text('Número de serie: ${a['numeroSerie'] ?? '—'}'), Text('Ingreso: ${fechaCorta(a['fechaIngreso'])}'), Text('Stock mínimo: ${a['stockMinimo'] ?? 0}'), Text('Cantidad total: ${a['cantidad'] ?? 0}'), if(mapa(a['stockPorEstado']).isNotEmpty) Wrap(spacing:6,children:[for(final e in mapa(a['stockPorEstado']).entries.where((e)=>entero(e.value)>0))Chip(label:Text('${etiqueta(e.key)}: ${e.value}'))]), Text('Disponible: ${a['cantidadDisponible'] ?? 0}'), Text('Estado: ${a['estadoActual'] ?? '—'}'),
        if(texto(a['observaciones']).isNotEmpty) Text('Observaciones: ${a['observaciones']}'),
      ]))),
      OutlinedButton.icon(onPressed:() => Navigator.push(context,MaterialPageRoute(builder:(_)=>GaleriaArticulo(id:entero(a['idArticulo'])))),icon:const Icon(Icons.photo_library_outlined),label:const Text('Ver todas las fotografías')),
      const SizedBox(height: 10), if(api.operativo && entero(a['cantidadDisponible'])>0) Wrap(spacing:8,runSpacing:8,children:[for(final r in ['prestamos','entregas','reservas']) ActionChip(label:Text(r=='prestamos'?'Prestar':r=='entregas'?'Entregar':'Reservar'),onPressed:() async { if(await registrarOperacion(context,r,preseleccion:a)) await recargar(); })]), FilledButton.tonalIcon(onPressed: () => Navigator.push(context, MaterialPageRoute(builder: (_) => HistorialArticulo(id: entero(a['idArticulo']), nombre: nombreArticulo(a)))), icon: const Icon(Icons.history), label: const Text('Ver historial del artículo')),
      if (api.inventario) ...[
        const SizedBox(height: 8), OutlinedButton.icon(onPressed: () async { if (await formularioArticulo(context, actual: a)) await recargar(); }, icon: const Icon(Icons.edit_outlined), label: const Text('Editar artículo')),
        if(entero(mapa(a['stockPorEstado'])['DISPONIBLE'])>0 || entero(mapa(a['stockPorEstado'])['REPARACION'])>0) OutlinedButton.icon(onPressed:()async{if(await gestionarEstado(context,a))await recargar();},icon:const Icon(Icons.build_outlined),label:const Text('Reparación / baja de stock')),
        const SizedBox(height: 8), OutlinedButton.icon(onPressed: () async { await subirFoto(context, entero(a['idArticulo'])); await recargar(); }, icon: const Icon(Icons.add_a_photo_outlined), label: const Text('Agregar fotografía')),
      ],
      const SizedBox(height:16), FutureBuilder<dynamic>(future:trazabilidad,builder:(c,s){if(s.hasError)return const Text('No se pudo cargar procedencia y tenedores. Verificá la API actualizada.');if(!s.hasData)return const Center(child:CircularProgressIndicator());final t=mapa(s.data);final don=(t['donaciones'] as List? ?? []).map(mapa);final prest=(t['prestamos'] as List? ?? []).map(mapa);return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('Procedencia',style:Theme.of(context).textTheme.titleLarge),if(don.isEmpty)const ListTile(title:Text('Sin donaciones vinculadas')),for(final d in don)Card(child:ListTile(leading:const Icon(Icons.volunteer_activism_outlined),title:Text(texto(d['nombre'])),subtitle:Text('${fechaCorta(d['fecha'])} · ${d['cantidad']} unidades · Donación #${d['idDonacion']}'))),Text('Quién lo tiene',style:Theme.of(context).textTheme.titleLarge),if(prest.isEmpty)const ListTile(title:Text('Sin préstamos pendientes')),for(final p in prest)Card(child:ListTile(leading:const Icon(Icons.person_outline),title:Text(texto(p['nombre'])),subtitle:Text('${p['cantidadPendiente']} pendientes · ${p['telefono']??''} · Vence ${fechaCorta(p['fechaPrevistaDevolucion'])}')))]);}),
    ]));
  }
}

class GaleriaArticulo extends StatelessWidget {
  final int id; const GaleriaArticulo({super.key,required this.id});
  @override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:const Text('Fotografías')),body:FutureBuilder<List<Map<String,dynamic>>>(future:api.listar('articulos/$id/fotografias'),builder:(c,s){if(!s.hasData)return estadoFuturo(s);if(s.data!.isEmpty)return const Center(child:Text('No hay fotografías.'));return ListView(padding:const EdgeInsets.all(12),children:[for(final f in s.data!)if(texto(f['fotoUrl']).startsWith('/api/imagenes/articulos/'))Padding(padding:const EdgeInsets.only(bottom:12),child:Image.network('${api.baseUrl.substring(0,api.baseUrl.length-4)}${f['fotoUrl']}',headers:api.headers,errorBuilder:(_,__,___)=>const Text('Imagen no disponible.')))else const ListTile(title:Text('Imagen anterior no disponible desde este dispositivo.'))]);}));
}

Future<void> subirFoto(BuildContext context, int id) async {
  try {
    final file = await ImagePicker().pickImage(source: ImageSource.gallery, imageQuality: 70, maxWidth: 1200);
    if (file == null) return;
    final bytes = await file.readAsBytes();
    if (bytes.length > 4 * 1024 * 1024) throw ApiError('La fotografía debe ocupar menos de 4 MB.');
    await api.operacion('/articulos/$id/fotografia/archivo', {'nombreArchivo': file.name, 'base64': base64Encode(bytes)});
    if (context.mounted) aviso(context, 'Foto guardada en el servidor.');
  } catch(e) { if(context.mounted) aviso(context, '$e', error:true); }
}

class HistorialArticulo extends StatelessWidget {
  final int id; final String nombre;
  const HistorialArticulo({super.key, required this.id, required this.nombre});
  @override Widget build(BuildContext context) => Scaffold(appBar: AppBar(title: Text(nombre)), body: VistaMovimientos(path: '/articulos/$id/historial'));
}
class Historial extends StatelessWidget {
  final void Function(String) navegar;
  const Historial({super.key, required this.navegar});
  @override Widget build(BuildContext context) => const VistaMovimientos(path: '/historial');
}
class VistaMovimientos extends StatefulWidget {
  final String path;
  final String tipoInicial;
  const VistaMovimientos({super.key, required this.path,this.tipoInicial=''});
  @override State<VistaMovimientos> createState() => _VistaMovimientosState();
}
class _VistaMovimientosState extends State<VistaMovimientos> {
  late Future<List<Map<String, dynamic>>> futuro;
  String filtro = ''; String tipo = ''; DateTimeRange? periodo;
  @override void initState() { super.initState(); tipo=widget.tipoInicial; futuro = cargar(); }
  Future<List<Map<String, dynamic>>> cargar() async => (await api.request('GET', widget.path) as List).map((x) => mapa(x)).toList();
  @override Widget build(BuildContext context) => FutureBuilder<List<Map<String, dynamic>>>(future: futuro, builder: (c, snap) {
    if (!snap.hasData) return estadoFuturo(snap);
    final tipos = snap.data!.map((m)=>texto(m['tipoOperacion'])).where((t)=>t.isNotEmpty).toSet().toList()..sort();
    final lista = snap.data!.where((m) => enPeriodo(m['fechaRegistro'],periodo) && (tipo.isEmpty || m['tipoOperacion']==tipo) && ('${m['tipoOperacion']} ${m['descripcionMovimiento']} ${mapa(m['articulo'])['codigoInventario']} ${nombreArticulo(mapa(m['articulo']))} ${mapa(m['usuario'])['nombre']} ${mapa(m['prestamo'])['nombreTercero']}').toLowerCase().contains(filtro.toLowerCase())).toList();
    return Column(children: [Padding(padding: const EdgeInsets.all(12), child: TextField(onChanged: (s) => setState(() => filtro = s), decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Buscar movimiento o artículo'))),
      Padding(padding:const EdgeInsets.symmetric(horizontal:12),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[barraPeriodo(context,periodo,(p)=>setState(()=>periodo=p)),const SizedBox(height:8),DropdownButtonFormField<String>(value:tipos.contains(tipo)?tipo:'',isExpanded:true,decoration:const InputDecoration(labelText:'Tipo de movimiento'),items:[const DropdownMenuItem(value:'',child:Text('Todos')),for(final t in tipos)DropdownMenuItem(value:t,child:Text(etiqueta(t)))],onChanged:(v)=>setState(()=>tipo=v??'')),const SizedBox(height:8),Text('${lista.length} movimientos')])),
      Expanded(child: lista.isEmpty ? const Center(child: Text('No hay movimientos')) : ListView.builder(padding: const EdgeInsets.all(12), itemCount: lista.length, itemBuilder: (c, i) {
        final m = lista[i]; final a = mapa(m['articulo']);
        return Card(child: ListTile(isThreeLine: true, leading: const CircleAvatar(child: Icon(Icons.swap_horiz)),
          title: Text(etiqueta(texto(m['tipoOperacion'])), style: const TextStyle(fontWeight: FontWeight.bold)),
          subtitle: Text('${fechaCorta(m['fechaRegistro'])} · ${a['codigoInventario'] ?? ''} · ${nombreArticulo(a)}\n${mapa(m['usuario'])['nombre'] ?? ''} · ${m['estadoAnterior'] ?? '—'} → ${m['estadoNuevo'] ?? '—'}\n${m['descripcionMovimiento'] ?? ''}'),
          trailing: Text('×${m['cantidad'] ?? '—'}', style: const TextStyle(fontWeight: FontWeight.bold)),
          onTap: entero(a['idArticulo']) == 0 ? null : () async {
            try { final actual = mapa(await api.request('GET', '/articulos/${a['idArticulo']}')); if (context.mounted) Navigator.push(context, MaterialPageRoute(builder: (_) => DetalleArticulo(articulo: actual))); }
            catch(e) { if(context.mounted) aviso(context, '$e', error:true); }
          }));
      }))]);
  });
}

class Campo {
  final String key, titulo;
  final bool numerico, obligatorio, multilinea, secreto, fecha;
  final List<String>? opciones;
  const Campo(this.key, this.titulo, {this.numerico = false, this.obligatorio = false, this.multilinea = false, this.secreto = false, this.fecha = false, this.opciones});
}

Future<Map<String, String>?> pedirDatos(BuildContext context, String titulo, List<Campo> campos, {Map<String, dynamic>? inicial}) async {
  final controllers = {for (final campo in campos) campo.key: TextEditingController(text: texto(inicial?[campo.key]))};
  final form = GlobalKey<FormState>();
  try {
    return await showDialog<Map<String, String>>(context: context, builder: (c) => AlertDialog(
      title: Text(titulo), content: SizedBox(width: 440, child: Form(key: form, child: SingleChildScrollView(child: Column(mainAxisSize: MainAxisSize.min, children: campos.map((f) => Padding(padding: const EdgeInsets.only(bottom: 12), child: f.opciones != null ? DropdownButtonFormField<String>(value: f.opciones!.contains(controllers[f.key]!.text) ? controllers[f.key]!.text : null, isExpanded:true, decoration: InputDecoration(labelText:f.titulo), items:f.opciones!.map((v)=>DropdownMenuItem(value:v,child:Text(etiqueta(v)))).toList(), onChanged:(v)=>controllers[f.key]!.text=v ?? '', validator:(v)=>f.obligatorio && v==null?'Seleccioná una opción':null) : TextFormField(
        controller: controllers[f.key], readOnly:f.fecha, onTap:f.fecha ? () async { final d=await showDatePicker(context:c,initialDate:DateTime.tryParse(controllers[f.key]!.text) ?? DateTime.now(),firstDate:DateTime(2000),lastDate:DateTime(2100)); if(d!=null) controllers[f.key]!.text=iso(d); } : null, keyboardType: f.numerico ? TextInputType.number : (f.multilinea ? TextInputType.multiline : TextInputType.text),
        maxLines: f.multilinea ? 3 : 1, obscureText: f.secreto, decoration: InputDecoration(labelText: f.titulo),
        validator: (s) { if(f.obligatorio && (s == null || s.trim().isEmpty)) return 'Campo obligatorio'; if(f.numerico && s != null && s.trim().isNotEmpty && (int.tryParse(s) == null || int.parse(s)<0)) return 'Ingresá un número entero'; return null; },
      ))).toList())))), actions: [
        TextButton(onPressed: () => Navigator.pop(c), child: const Text('Cancelar')),
        FilledButton(onPressed: () { if (form.currentState!.validate()) Navigator.pop(c, {for(final e in controllers.entries) e.key: campos.firstWhere((f)=>f.key==e.key).secreto?e.value.text:e.value.text.trim()}); }, child: const Text('Guardar')),
      ]));
  } finally { // Delay disposal until closing animation releases text fields.
    Future.delayed(const Duration(milliseconds: 400), () { for (final x in controllers.values) { x.dispose(); } });
  }
}

Future<Map<String, dynamic>?> elegirRegistro(BuildContext context, String titulo, String recurso, String idKey, String Function(Map<String, dynamic>) etiqueta, {bool Function(Map<String, dynamic>)? filtro}) async {
  try {
    final lista = (await api.listar(recurso)).where((r) => filtro?.call(r) ?? true).toList();
    if (!context.mounted) return null;
    if (lista.isEmpty && recurso!='entidades') { aviso(context, 'No hay registros de $titulo. Primero cargalos desde el menú correspondiente.', error:true); return null; }
    String q=''; return showDialog<Map<String, dynamic>>(context: context, builder: (c) => StatefulBuilder(builder:(c,setLocal){final items=lista.where((a)=> (recurso!='entidades'||q.trim().isNotEmpty) && (etiqueta(a).toLowerCase().contains(q.toLowerCase()) || (recurso=='entidades'&&texto(a['documento']??a['documentoIdentidad']).replaceAll(RegExp(r'[^0-9]'),'').contains(q.replaceAll(RegExp(r'[^0-9]'),'') )&&q.contains(RegExp(r'[0-9]'))) || (recurso=='articulos'&&['descripcion','marca','modelo','numeroSerie','categoriaNombre','ubicacionNombre'].any((k)=>texto(a[k]).toLowerCase().contains(q.toLowerCase()))))).toList();return AlertDialog(title: Text('Seleccionar $titulo'), content: SizedBox(width:430,height:380,child:Column(children:[TextField(decoration:const InputDecoration(prefixIcon:Icon(Icons.search),hintText:'Buscar'),onChanged:(v)=>setLocal(()=>q=v)),const SizedBox(height:8),Expanded(child:ListView.builder(itemCount:items.length,itemBuilder:(c,i)=>ListTile(title:Text(etiqueta(items[i])),onTap:()=>Navigator.pop(c,items[i]))))])), actions:[if(recurso=='entidades'&&!api.lectura)TextButton(onPressed:()async{final t=await pedirDatos(c,'Registrar tercero',[const Campo('nombre','Nombre',obligatorio:true),const Campo('tipoTercero','Tipo',opciones:['PERSONA','FAMILIA','INSTITUCION','ORGANIZACION'],obligatorio:true),const Campo('documento','Cédula de identidad',obligatorio:true),const Campo('telefono','Teléfono'),const Campo('direccion','Dirección')],inicial:{'tipoTercero':'PERSONA'});if(t==null||!c.mounted)return;try{final nuevo=await api.crear('entidades',t);if(c.mounted)Navigator.pop(c,nuevo);}catch(e){if(c.mounted)aviso(c,'$e',error:true);}},child:const Text('Registrar tercero')),TextButton(onPressed:()=>Navigator.pop(c),child:const Text('Cancelar'))]);}));
  } catch (e) { if(context.mounted) aviso(context, '$e', error:true); return null; }
}

Future<void> mostrarHistorialTercero(BuildContext context,Map<String,dynamic> t)async{
  final id=entero(t['idEntidad']??t['idTercero']);await Navigator.push(context,MaterialPageRoute(builder:(_)=>Scaffold(appBar:AppBar(title:Text(nombreTercero(t))),body:FutureBuilder<List<Map<String,dynamic>>>(future:api.listar('terceros/$id/historial'),builder:(c,s){if(!s.hasData)return estadoFuturo(s);return ListView(padding:const EdgeInsets.all(12),children:[if(s.data!.isEmpty)const ListTile(title:Text('Sin operaciones registradas')),for(final m in s.data!)Card(child:ListTile(title:Text(texto(m['tipo'])),subtitle:Text("${fechaCorta(m['fecha'])} · ${m['codigo']} · ${m['descripcion']} · ${m['cantidad']} unidades · ${m['estado']}"),onTap:()=>abrirArticulo(c,entero(m['idArticulo']))))]);}))));
}

Future<bool> registrarOperacion(BuildContext context, String recurso, {Map<String,dynamic>? preseleccion}) async {
  final tercero = await elegirRegistro(context, 'destinatario', 'entidades', 'idEntidad', nombreTercero);
  if(tercero == null || !context.mounted) return false;
  final articulo = preseleccion ?? await elegirRegistro(context, 'artículo con stock disponible', 'articulos', 'idArticulo',
    (x) => '${x['codigoInventario']} · ${nombreArticulo(x)} (${entero(x['cantidadDisponible'])} disponibles)',
    filtro: (x) => entero(x['cantidadDisponible']) > 0);
  if(articulo == null || !context.mounted) return false;
  final fechaExtra = recurso == 'prestamos' ? [const Campo('fechaPrevistaDevolucion', 'Fecha prevista de devolución', fecha:true, obligatorio:true)] :
    recurso == 'reservas' ? [const Campo('fechaPrevistaEntrega', 'Fecha prevista de entrega', fecha:true)] :
    recurso == 'entregas' ? [const Campo('motivoCampana', 'Motivo / campaña')] : <Campo>[];
  final data = await pedirDatos(context, 'Registrar ${recurso == 'prestamos' ? 'préstamo' : recurso == 'entregas' ? 'entrega' : 'reserva'}', [
    const Campo('cantidad','Cantidad',numerico:true,obligatorio:true), ...fechaExtra,
    const Campo('observaciones','Observaciones',multilinea:true),
  ], inicial: {'cantidad': '1', if(recurso == 'prestamos') 'fechaPrevistaDevolucion': DateTime.now().add(const Duration(days:7)).toIso8601String().substring(0,10)});
  if(data == null || !context.mounted) return false;
  final cantidad = int.tryParse(data['cantidad'] ?? '') ?? 0;
  if(recurso == 'prestamos' && (DateTime.tryParse(texto(data['fechaPrevistaDevolucion']))?.isBefore(dia(DateTime.now())) ?? true)) { aviso(context,'La fecha prevista no puede ser anterior a hoy.',error:true);return false; }
  if(cantidad < 1 || cantidad > entero(articulo['cantidadDisponible'])) { aviso(context, 'Cantidad inválida. Disponible: ${articulo['cantidadDisponible']}', error:true); return false; }
  try {
    await api.crear(recurso, {
      'receptor': {'idEntidad': entero(tercero['idEntidad'] ?? tercero['idTercero'])},
      'responsable': {'idUsuario': api.idUsuario}, 'autorizador': {'idUsuario': api.idUsuario},
      'articulo': {'idArticulo': entero(articulo['idArticulo'])},
      ...data, 'cantidad': cantidad,
      if(recurso == 'prestamos' && texto(data['fechaPrevistaDevolucion']).isEmpty) 'fechaPrevistaDevolucion': DateTime.now().add(const Duration(days:7)).toIso8601String().substring(0,10),
    });
    if(context.mounted) aviso(context, 'Operación registrada. Stock actualizado.'); return true;
  } catch(e) { if(context.mounted) aviso(context,'$e',error:true); return false; }
}

Future<bool> devolverPrestamo(BuildContext context, Map<String, dynamic> p) async {
  final pendiente = entero(p['cantidadPendiente']);
  if(pendiente < 1) { aviso(context, 'Este préstamo no tiene unidades pendientes.'); return false; }
  final data = await pedirDatos(context, 'Devolución parcial · préstamo #${p['idPrestamo']}', [
    const Campo('cantidad', 'Cantidad a devolver',numerico:true,obligatorio:true),
    const Campo('estadoDevolucion','Condición al devolver', opciones: condiciones, obligatorio:true),
    const Campo('observaciones','Observaciones',multilinea:true),
  ], inicial: {'cantidad': '$pendiente', 'estadoDevolucion':'BUENO'});
  if(data == null || !context.mounted) return false;
  final qty = int.tryParse(data['cantidad'] ?? '0') ?? 0;
  if(qty < 1 || qty > pendiente) { aviso(context, 'Ingresá entre 1 y $pendiente unidades.',error:true); return false; }
  try {
    final result = await api.operacion('/prestamos/${p['idPrestamo']}/devolucion', {
      'cantidad': qty, 'estadoDevolucion': texto(data['estadoDevolucion']).toUpperCase(),
      'observaciones': data['observaciones'], 'responsableRecepcionDevolucion': {'idUsuario':api.idUsuario},
    });
    if(context.mounted) aviso(context, 'Devolución registrada. Restan ${result['cantidadPendiente']} unidades.');return true;
  } catch(e) { if(context.mounted) aviso(context,'$e',error:true);return false; }
}

Future<bool> reservaAccion(BuildContext context, Map<String, dynamic> reserva, String accion) async {
  if(!await confirmar(context, accion == 'cancelar' ? 'Cancelar reserva' : 'Completar reserva', 'Esta acción actualizará el stock y el historial. ¿Confirmás?')) return false;
  try {
    await api.operacion('/reservas/${reserva['idReserva']}/$accion', {'idUsuario': api.idUsuario});
    if(context.mounted) aviso(context, 'Reserva ${accion == 'cancelar' ? 'cancelada' : 'completada'}.');return true;
  } catch(e) { if(context.mounted) aviso(context,'$e',error:true);return false; }
}

class Listado extends StatefulWidget {
  final String recurso;
  final void Function(String)? navegar;
  final bool soloPendientes;
  const Listado({super.key, required this.recurso, this.navegar, this.soloPendientes = false});
  @override State<Listado> createState() => _ListadoState();
}
class _ListadoState extends State<Listado> {
  late Future<List<Map<String,dynamic>>> futuro;
  String filtro = '';
  @override void initState() { super.initState(); refrescar(); }
  void refrescar() { if (mounted) setState(() { futuro = api.listar(widget.recurso); }); }
  bool get permiteAlta => !widget.soloPendientes && (widget.recurso == 'usuarios' ? api.admin : ['categorias','ubicaciones','donaciones'].contains(widget.recurso) ? api.inventario : api.operativo);
  String idCampo(String r) => const {'donaciones':'idDonacion','prestamos':'idPrestamo','entregas':'idEntrega','reservas':'idReserva','entidades':'idEntidad','categorias':'idCategoria','ubicaciones':'idUbicacion','usuarios':'idUsuario'}[r] ?? 'id';
  String titulo(Map<String,dynamic> item) {
    switch(widget.recurso) {
      case 'donaciones': return 'Donación #${item['idDonacion']} · ${nombreTercero(mapa(item['donante']))}';
      case 'prestamos': return 'Préstamo #${item['idPrestamo']} · ${nombreArticulo(mapa(item['articulo']))}';
      case 'entregas': return 'Entrega #${item['idEntrega']} · ${nombreArticulo(mapa(item['articulo']))}';
      case 'reservas': return 'Reserva #${item['idReserva']} · ${nombreArticulo(mapa(item['articulo']))}';
      case 'usuarios': return '${item['nombre'] ?? ''} ${item['apellido'] ?? ''}';
      case 'entidades': return nombreTercero(item);
      default: return texto(item['nombre']);
    }
  }
  String detalle(Map<String,dynamic> item) {
    switch(widget.recurso) {
      case 'donaciones': return 'Fecha: ${fechaCorta(item['fechaRecepcion'])}';
      case 'prestamos': return '${nombreTercero(mapa(item['receptor']))} · ${vencido(item) ? 'VENCIDO' : item['estado']}\nVence: ${fechaCorta(item['fechaPrevistaDevolucion'])} · Prestado: ${item['cantidad']} · Devuelto: ${item['cantidadDevuelta']} · Pendiente: ${item['cantidadPendiente']}';
      case 'entregas': return '${nombreTercero(mapa(item['receptor']))} · ${item['cantidad']} unidades · ${fechaCorta(item['fechaEntrega'])}';
      case 'reservas': return '${nombreTercero(mapa(item['receptor']))} · ${item['cantidad']} unidades · ${item['estado']}';
      case 'usuarios': return '${item['username'] ?? item['usuario']} · ${item['rol']} · ${item['activo'] == false ? 'Inactivo' : 'Activo'}';
      case 'entidades': return '${item['tipo'] ?? item['tipoTercero'] ?? ''} · ${item['telefono'] ?? ''}';
      default: return texto(item['descripcion']);
    }
  }
  Future<void> alta({Map<String,dynamic>? actual}) async {
    bool ok = false; final r = widget.recurso;
    if(r == 'donaciones') { ok = await registrarDonacion(context); }
    else if(['prestamos','entregas','reservas'].contains(r)) { ok = await registrarOperacion(context, r); }
    else if(r == 'entidades') {
      final datos = await pedirDatos(context, actual == null ? 'Nuevo tercero' : 'Editar tercero', [
        const Campo('nombre', 'Nombre completo', obligatorio:true), const Campo('tipoTercero', 'Tipo de tercero', obligatorio:true, opciones:['PERSONA','FAMILIA','INSTITUCION','ORGANIZACION']),
        const Campo('documento','Cédula de identidad',obligatorio:true),const Campo('telefono','Teléfono'),const Campo('direccion','Dirección'),const Campo('observaciones','Observaciones',multilinea:true),
      ], inicial: {...?actual, 'nombre': actual?['nombreCompleto'] ?? actual?['nombre'], 'tipoTercero': actual?['tipoTercero'] ?? actual?['tipo'] ?? 'PERSONA'});
      if(datos == null || !mounted) return;
      datos['tipoTercero'] = texto(datos['tipoTercero']).toUpperCase();
      if(!['PERSONA','FAMILIA','INSTITUCION','ORGANIZACION'].contains(datos['tipoTercero'])) { aviso(context,'Tipo de tercero no válido.', error:true);return; }
      try { if(actual == null) { await api.crear(r, datos); } else { await api.editar(r, entero(actual['idEntidad'] ?? actual['idTercero']), datos); } ok = true; } catch(e) { if(mounted) aviso(context,'$e',error:true); }
    } else if(r == 'categorias' || r == 'ubicaciones') {
      final datos = await pedirDatos(context, actual == null ? 'Nuevo registro' : 'Editar registro', [const Campo('nombre','Nombre',obligatorio:true), const Campo('descripcion','Descripción')], inicial: actual);
      if(datos == null || !mounted) return;
      try { if(actual == null) { await api.crear(r,datos); } else { await api.editar(r,entero(actual[idCampo(r)]),datos); } ok = true; } catch(e) { if(mounted) aviso(context,'$e',error:true); }
    } else if(r == 'usuarios') {
      final datos = await pedirDatos(context, actual == null ? 'Crear usuario' : 'Editar usuario', [
        const Campo('nombre','Nombre',obligatorio:true),const Campo('apellido','Apellido'),const Campo('username','Nombre de usuario',obligatorio:true),
        Campo('passwordHash',actual == null ? 'Contraseña (mínimo 6 caracteres)' : 'Nueva contraseña (dejar vacío para conservar)', obligatorio:actual == null,secreto:true),
        const Campo('email','Email (opcional)'),const Campo('rol','Rol',obligatorio:true, opciones: ['ADMINISTRADOR','RESPONSABLE_INVENTARIO','USUARIO_OPERATIVO','CONSULTA']), const Campo('activo','Cuenta activa', opciones:['true','false']),
      ], inicial: {...?actual,'passwordHash':'','username':actual?['username'] ?? actual?['usuario'],'rol':actual?['rol'] ?? 'CONSULTA', 'activo': actual?['activo'] == false ? 'false' : 'true'});
      if(datos == null || !mounted) return;
      datos['rol'] = texto(datos['rol']).toUpperCase();
      if(!['ADMINISTRADOR','RESPONSABLE_INVENTARIO','USUARIO_OPERATIVO','CONSULTA'].contains(datos['rol'])) { aviso(context,'El rol no es válido.',error:true);return; }
      if((actual == null || texto(datos['passwordHash']).isNotEmpty) && texto(datos['passwordHash']).length < 6) { aviso(context,'La contraseña debe tener al menos 6 caracteres.',error:true);return; }
      try { if(actual!=null && entero(actual['idUsuario'])==api.idUsuario && (datos['activo']=='false'||datos['rol']!=api.rol)){aviso(context,'No podés desactivar tu propia cuenta ni cambiar tu propio rol desde esta sesión.',error:true);return;} final payload = <String,dynamic>{...datos, 'activo':datos['activo'] != 'false'}; if(actual == null) { await api.crear(r,payload); } else { await api.editar(r,entero(actual['idUsuario']),payload); } ok = true; } catch(e) { if(mounted) aviso(context,'$e',error:true); }
    }
    if(ok && mounted) { aviso(context,'Guardado correctamente.'); refrescar(); }
  }
  @override Widget build(BuildContext context) => FutureBuilder<List<Map<String,dynamic>>>(future: futuro, builder:(c, snap) {
    if(!snap.hasData) return estadoFuturo(snap);
    final lista = snap.data!.where((a) => (!widget.soloPendientes || entero(a['cantidadPendiente']) > 0) && ('${titulo(a)} ${detalle(a)} ${widget.recurso=='entidades'?texto(a['documentoIdentidad']??a['documento']):''}').toLowerCase().contains(filtro.toLowerCase())).toList();
    return Column(children: [Padding(padding: const EdgeInsets.all(12),child: Row(children:[
      Expanded(child: TextField(onChanged:(s) => setState(() => filtro=s), decoration: const InputDecoration(prefixIcon:Icon(Icons.search),hintText:'Buscar en esta sección'))),
      if(permiteAlta) ...[const SizedBox(width:8), IconButton.filled(onPressed: () => alta(), icon: const Icon(Icons.add), tooltip:'Agregar')],
    ])),
    Expanded(child:lista.isEmpty ? const Center(child:Text('No hay registros para mostrar')) : ListView.builder(padding:const EdgeInsets.all(12),itemCount:lista.length,itemBuilder:(c,i){
      final item=lista[i];final pendiente=entero(item['cantidadPendiente']);
      return Card(child:Padding(padding:const EdgeInsets.symmetric(vertical:4),child: Column(children:[
        ListTile(leading:CircleAvatar(backgroundColor:const Color(0xFFF2E6ED),child: Icon(secciones.firstWhere((s)=>s.recurso==widget.recurso).icono,color:vino)),
          title:Text(titulo(item),style:const TextStyle(fontWeight:FontWeight.w600)),subtitle:Text(detalle(item)),isThreeLine:['prestamos','entregas','reservas'].contains(widget.recurso),
          trailing:widget.recurso=='entidades'&&api.inventario?IconButton(icon:const Icon(Icons.edit_outlined),tooltip:'Editar tercero',onPressed:()=>alta(actual:item)):null, onTap: widget.recurso=='entidades'?()=>mostrarHistorialTercero(context,item):['categorias','ubicaciones','usuarios'].contains(widget.recurso) && permiteAlta ? () => alta(actual:item) : () => detalleRegistro(context, widget.recurso, item)),
        if(widget.recurso == 'prestamos' && pendiente > 0 && !['ANULADO','DEVUELTO'].contains(item['estado']) && api.operativo)
          Align(alignment: Alignment.centerRight,child: Padding(padding:const EdgeInsets.only(right:12,bottom:8),child:FilledButton.tonalIcon(onPressed: () async { if(await devolverPrestamo(context,item)) refrescar(); },icon:const Icon(Icons.assignment_return_outlined),label:Text('Devolver ($pendiente pendientes)')))),
        if(widget.recurso == 'reservas' && api.operativo && !['CANCELADA','COMPLETADA'].contains(texto(item['estado']).toUpperCase()))
          Padding(padding:const EdgeInsets.fromLTRB(10,0,10,10),child:Wrap(spacing:8,children:[
            OutlinedButton(onPressed:() async { if(await reservaAccion(context,item,'cancelar')) refrescar(); },child:const Text('Cancelar')),
            FilledButton.tonal(onPressed:() async { if(await reservaAccion(context,item,'completar')) refrescar(); },child:const Text('Completar entrega')),
          ])),
      ])));
    }))]);
  });
}

