package com.ong.inventario_api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Configuration
public class Sesiones implements WebMvcConfigurer, HandlerInterceptor {
    private record Sesion(int usuario, Instant vence) {}
    private final Map<String,Sesion> sesiones = new ConcurrentHashMap<>();
    private final JdbcTemplate jdbc;
    public Sesiones(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public String crear(int usuario) {
        sesiones.entrySet().removeIf(e -> e.getValue().vence().isBefore(Instant.now()));
        String token = UUID.randomUUID().toString()+UUID.randomUUID();
        sesiones.put(token,new Sesion(usuario,Instant.now().plusSeconds(12*3600))); return token;
    }
    public void cerrar(String token) { if(token!=null) sesiones.remove(token); }
    public int actor() {
        var attrs=(ServletRequestAttributes)RequestContextHolder.currentRequestAttributes();
        return (Integer)attrs.getRequest().getAttribute("mcv.actor");
    }
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(this).addPathPatterns("/api/**"); }
    @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler) {
        String path=req.getRequestURI().substring(req.getContextPath().length()); String method=req.getMethod();
        if(method.equals("OPTIONS") || (method.equals("GET") && path.equals("/api/salud")) || (method.equals("POST") && path.equals("/api/auth/login"))) return true;
        String header=req.getHeader("Authorization"); String token=header!=null&&header.startsWith("Bearer ")?header.substring(7):"";
        Sesion sesion=sesiones.get(token);
        if(sesion==null||!sesion.vence().isAfter(Instant.now())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Iniciá sesión nuevamente.");
        List<String> roles=jdbc.query("SELECT COALESCE((SELECT r.nombre FROM usuario_rol ur JOIN rol r ON r.id_rol=ur.id_rol WHERE ur.id_usuario=u.id_usuario ORDER BY CASE LOWER(r.nombre) WHEN 'administrador' THEN 1 WHEN 'responsable de inventario' THEN 2 WHEN 'usuario operativo' THEN 3 ELSE 4 END LIMIT 1),'Consulta') FROM usuario u WHERE u.id_usuario=? AND u.activo",(rs,n)->rs.getString(1),sesion.usuario());
        if(roles.isEmpty()) { sesiones.remove(token); throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Usuario inactivo."); }
        req.setAttribute("mcv.actor",sesion.usuario());
        if(path.equals("/api/auth/logout") && method.equals("POST")) return true;
        if(method.equals("GET")) return true;
        String rol=roles.get(0).toLowerCase(Locale.ROOT); boolean admin=rol.equals("administrador"), inventario=admin||rol.equals("responsable de inventario"), operativo=inventario||rol.equals("usuario operativo");
        String recurso=path.substring(5).split("/",2)[0];
        boolean permitido=false;
        if(Set.of("usuarios","usuario").contains(recurso)) permitido=admin;
        else if(Set.of("categorias","categoria","ubicaciones","ubicacion","articulos","articulo").contains(recurso)) permitido=inventario;
        else if(Set.of("entidades","terceros","tercero").contains(recurso)) permitido=inventario||(operativo&&method.equals("POST"));
        else if(method.equals("POST")&&Set.of("donaciones","donacion").contains(recurso)) permitido=inventario;
        else if(method.equals("POST")&&Set.of("prestamos","prestamo","entregas","entrega","reservas","reserva").contains(recurso)) permitido=operativo;
        if(!permitido) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Tu perfil no permite esta operación.");
        return true;
    }
}
