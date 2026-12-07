package com.bexai.inventoryservice.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.bexai.inventoryservice.dto.BalanceAnioVsMesResponse;
import com.bexai.inventoryservice.dto.CapacidadCentroResponse;
import com.bexai.inventoryservice.dto.DatosReporte;
import com.bexai.inventoryservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.inventoryservice.dto.ReporteItemTiendaResponse;
import com.bexai.inventoryservice.enums.EstadoStock;
import com.bexai.inventoryservice.enums.NivelOcupacion;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.model.Sucursal;
import com.bexai.inventoryservice.model.Ubicacion;
import com.bexai.inventoryservice.repository.ReporteRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReporteGerencialService {

    private static final Set<SeveridadAlerta> SEVERIDADES_CRITICAS = Set.of(
            SeveridadAlerta.QUIEBRE_CRITICO, SeveridadAlerta.STOCK_CRITICO_INMINENTE);
    private static final Locale LOCALE_CL = Locale.of("es", "CL");

    private final ReporteRepository reporteRepository;

    @Value("${report.capacidad.default-unidades:200}")
    private long capacidadPorDefecto;

    @Value("${report.cuadratura.meta:99.0}")
    private double metaCuadratura;

    public ReporteGerencialSummaryResponse summary() {
        return summary(reporteRepository.cargarDatos(), null);
    }

    public ReporteGerencialSummaryResponse summary(Long sucursalId) {
        return summary(reporteRepository.cargarDatos(), sucursalId);
    }

    public List<CapacidadCentroResponse> capacidadCentros() {
        return capacidadCentros(reporteRepository.cargarDatos());
    }

    public List<ReporteItemTiendaResponse> tiendas() {
        return tiendas(reporteRepository.cargarDatos());
    }

    public List<ReporteItemTiendaResponse> tiendas(Long sucursalId) {
        return tiendas(filtrarPorSucursal(reporteRepository.cargarDatos(), sucursalId));
    }

    public BalanceAnioVsMesResponse balance() {
        return balance(reporteRepository.cargarDatos());
    }

    public ReporteGerencialSummaryResponse summary(DatosReporte d) {
        return summary(d, null);
    }

    public ReporteGerencialSummaryResponse summary(DatosReporte datos, Long sucursalId) {
        DatosReporte d = filtrarPorSucursal(datos, sucursalId);
        Map<String, Producto> productos = indexarProductos(d);
        LocalDate hoy = LocalDate.now();

        long unidades = 0;
        double valorTotal = 0;
        int quiebres = 0;
        int bajoMinimo = 0;

        for (InventarioSucursal s : d.getStock()) {
            int cantidad = nz(s.getStockTienda());
            Producto producto = productos.get(clave(s.getSku()));
            unidades += cantidad;
            valorTotal += cantidad * valorDe(producto);

            EstadoStock estado = estadoDe(cantidad, producto);
            if (estado == EstadoStock.QUIEBRE) {
                quiebres++;
            } else if (estado == EstadoStock.BAJO_MINIMO) {
                bajoMinimo++;
            }
        }

        var alertasActivas = d.getAlertas().stream()
                .filter(a -> !Boolean.TRUE.equals(a.getAtendida()))
                .toList();
        int alertasCriticas = (int) alertasActivas.stream()
                .filter(a -> a.getSeveridad() != null && SEVERIDADES_CRITICAS.contains(a.getSeveridad()))
                .count();

        var pendientes = d.getSolicitudes().stream()
                .filter(s -> "Pendiente".equalsIgnoreCase(s.getEstado()))
                .toList();
        int urgentes = (int) pendientes.stream()
                .filter(s -> "Urgente".equalsIgnoreCase(s.getPrioridad()))
                .count();

        List<ConteoFisico> conteosMes = filtrar(d.getConteos(), ConteoFisico::getFechaHora,
                f -> enMes(f, hoy.getYear(), hoy.getMonthValue()));

        long capacidadRed = capacidadPorDefecto * d.getSucursales().size();
        double ocupacionRed = (capacidadRed > 0) ? redondear(unidades * 100.0 / capacidadRed, 1) : 0.0;

        LocalDate mesPrevio = hoy.minusMonths(1);
        List<ConteoFisico> conteosMesPrevio = filtrar(d.getConteos(), ConteoFisico::getFechaHora,
                f -> enMes(f, mesPrevio.getYear(), mesPrevio.getMonthValue()));
        double variacion = (!conteosMes.isEmpty() && !conteosMesPrevio.isEmpty())
                ? redondear(porcentajeCuadratura(conteosMes) - porcentajeCuadratura(conteosMesPrevio), 1)
                : 0.0;

        return ReporteGerencialSummaryResponse.builder()
                .totalSucursales(d.getSucursales().size())
                .totalProductosActivos(d.getProductos().size())
                .unidadesTotales(unidades)
                .valorInventarioTotal(redondear(valorTotal, 2))
                .skusEnQuiebre(quiebres)
                .skusBajoMinimo(bajoMinimo)
                .alertasActivas(alertasActivas.size())
                .alertasCriticas(alertasCriticas)
                .solicitudesPendientes(pendientes.size())
                .solicitudesUrgentes(urgentes)
                .mermaValorizadaMes(redondear(mermaValorizada(conteosMes, productos), 2))
                .capacidadRedTotales(capacidadRed)
                .porcentajeOcupacionRed(ocupacionRed)
                .porcentajeCuadratura(porcentajeCuadratura(d.getConteos()))
                .variacionCuadratura(variacion)
                .metaCuadratura(metaCuadratura)
                .generadoEn(LocalDateTime.now())
                .build();
    }

    public List<CapacidadCentroResponse> capacidadCentros(DatosReporte d) {
        return d.getSucursales().stream()
                .map(sucursal -> {
                    List<InventarioSucursal> stock = stockDe(d, sucursal.getIdSucursal());
                    long unidades = stock.stream().mapToLong(s -> nz(s.getStockTienda())).sum();
                    long ubicaciones = stock.stream()
                            .filter(s -> nz(s.getStockTienda()) > 0 && s.getUbicacion() != null)
                            .map(s -> ubicacionTexto(s.getUbicacion()))
                            .distinct()
                            .count();
                    double porcentaje = (capacidadPorDefecto > 0)
                            ? redondear(unidades * 100.0 / capacidadPorDefecto, 1)
                            : 0.0;

                    return CapacidadCentroResponse.builder()
                            .sucursalId(sucursal.getIdSucursal())
                            .nombreSucursal(sucursal.getNombreSucursal())
                            .ciudad(sucursal.getCiudad())
                            .region(sucursal.getRegion())
                            .skusDistintos(stock.size())
                            .unidadesAlmacenadas(unidades)
                            .ubicacionesOcupadas(ubicaciones)
                            .capacidadMaximaUnidades(capacidadPorDefecto)
                            .porcentajeOcupacion(porcentaje)
                            .nivel(nivelDe(porcentaje))
                            .estado(estadoCapacidad(porcentaje))
                            .build();
                })
                .sorted(Comparator.comparing(CapacidadCentroResponse::getPorcentajeOcupacion, Comparator.reverseOrder()))
                .toList();
    }

    public List<ReporteItemTiendaResponse> tiendas(DatosReporte d) {
        Map<String, Producto> productos = indexarProductos(d);
        LocalDate hoy = LocalDate.now();

        return d.getSucursales().stream()
                .map(sucursal -> {
                    Long id = sucursal.getIdSucursal();
                    List<InventarioSucursal> stock = stockDe(d, id);

                    long unidades = 0;
                    double valor = 0;
                    int quiebres = 0;
                    int bajoMinimo = 0;
                    for (InventarioSucursal s : stock) {
                        int cantidad = nz(s.getStockTienda());
                        Producto producto = productos.get(clave(s.getSku()));
                        unidades += cantidad;
                        valor += cantidad * valorDe(producto);

                        EstadoStock estado = estadoDe(cantidad, producto);
                        if (estado == EstadoStock.QUIEBRE) {
                            quiebres++;
                        } else if (estado == EstadoStock.BAJO_MINIMO) {
                            bajoMinimo++;
                        }
                    }

                    int pendientes = (int) d.getSolicitudes().stream()
                            .filter(s -> Objects.equals(s.getSucursalId(), id))
                            .filter(s -> "Pendiente".equalsIgnoreCase(s.getEstado()))
                            .count();

                    List<ConteoFisico> conteosMes = filtrar(
                            d.getConteos().stream().filter(c -> Objects.equals(c.getSucursalId(), id)).toList(),
                            ConteoFisico::getFechaHora,
                            f -> enMes(f, hoy.getYear(), hoy.getMonthValue()));

                    double mermaMes = redondear(mermaValorizada(conteosMes, productos), 2);
                    int cantMermas = (int) mermaUnidades(conteosMes);
                    double montoDesc = redondear(descalceAbsolutoValorizado(conteosMes, productos), 2);
                    double pctDesc = (valor > 0) ? redondear(montoDesc * 100.0 / valor, 1) : 0.0;

                    return ReporteItemTiendaResponse.builder()
                            .sucursalId(id)
                            .nombreSucursal(sucursal.getNombreSucursal())
                            .ciudad(sucursal.getCiudad())
                            .region(sucursal.getRegion())
                            .skusRegistrados(stock.size())
                            .unidadesTotales(unidades)
                            .valorInventario(redondear(valor, 2))
                            .skusEnQuiebre(quiebres)
                            .skusBajoMinimo(bajoMinimo)
                            .solicitudesPendientes(pendientes)
                            .mermaValorizadaMes(mermaMes)
                            .cantidadMermas(cantMermas)
                            .montoDescalce(montoDesc)
                            .porcentajeDescalce(pctDesc)
                            .build();
                })
                .sorted(Comparator.comparing(ReporteItemTiendaResponse::getValorInventario, Comparator.reverseOrder()))
                .toList();
    }

    public BalanceAnioVsMesResponse balance(DatosReporte d) {
        Map<String, Producto> productos = indexarProductos(d);
        LocalDate hoy = LocalDate.now();
        int anio = hoy.getYear();
        int mes = hoy.getMonthValue();
        LocalDate mesPrevio = hoy.minusMonths(1);

        List<ConteoFisico> conteosAnio = filtrar(d.getConteos(), ConteoFisico::getFechaHora, f -> enAnio(f, anio));
        List<ConteoFisico> conteosMes = filtrar(conteosAnio, ConteoFisico::getFechaHora, f -> enMes(f, anio, mes));
        List<ConteoFisico> conteosMesAnterior = filtrar(d.getConteos(), ConteoFisico::getFechaHora,
                f -> enMes(f, mesPrevio.getYear(), mesPrevio.getMonthValue()));
        List<ConteoFisico> conteosAnioAnterior = filtrar(d.getConteos(), ConteoFisico::getFechaHora,
                f -> enAnio(f, anio - 1));

        int alertasAnio = filtrar(d.getAlertas(), Alerta::getFechaHora, f -> enAnio(f, anio)).size();
        int alertasMes = filtrar(d.getAlertas(), Alerta::getFechaHora, f -> enMes(f, anio, mes)).size();
        int solicitudesAnio = filtrar(d.getSolicitudes(), SolicitudReposicion::getFechaIso, f -> enAnio(f, anio)).size();
        int solicitudesMes = filtrar(d.getSolicitudes(), SolicitudReposicion::getFechaIso, f -> enMes(f, anio, mes)).size();

        double mermaAnio = mermaValorizada(conteosAnio, productos);
        double mermaMes = mermaValorizada(conteosMes, productos);
        double mermaMesAnterior = mermaValorizada(conteosMesAnterior, productos);
        double mermaAnioAnterior = mermaValorizada(conteosAnioAnterior, productos);

        double porcentaje = (mermaAnio > 0) ? redondear(mermaMes * 100.0 / mermaAnio, 1) : 0.0;
        double variacionAnio = (mermaAnioAnterior > 0)
                ? redondear((mermaAnio - mermaAnioAnterior) * 100.0 / mermaAnioAnterior, 1)
                : 0.0;

        return BalanceAnioVsMesResponse.builder()
                .anio(anio)
                .mes(mes)
                .nombreMes(hoy.getMonth().getDisplayName(TextStyle.FULL, LOCALE_CL))
                .conteosAnio(conteosAnio.size())
                .conteosMes(conteosMes.size())
                .mermaUnidadesAnio(mermaUnidades(conteosAnio))
                .mermaUnidadesMes(mermaUnidades(conteosMes))
                .mermaValorizadaAnio(redondear(mermaAnio, 2))
                .mermaValorizadaMes(redondear(mermaMes, 2))
                .mesAnteriorValorStock(redondear(mermaMesAnterior, 2))
                .alertasAnio(alertasAnio)
                .alertasMes(alertasMes)
                .solicitudesAnio(solicitudesAnio)
                .solicitudesMes(solicitudesMes)
                .porcentajeMermaMesSobreAnio(porcentaje)
                .variacionAnioPorcentaje(variacionAnio)
                .build();
    }

    private DatosReporte filtrarPorSucursal(DatosReporte d, Long sucursalId) {
        if (sucursalId == null) {
            return d;
        }
        List<Sucursal> sucursales = d.getSucursales().stream()
                .filter(s -> Objects.equals(s.getIdSucursal(), sucursalId))
                .toList();
        if (sucursales.isEmpty()) {
            throw new RecursoNoEncontradoException("Sucursal no encontrada: " + sucursalId);
        }
        return DatosReporte.builder()
                .sucursales(sucursales)
                .productos(d.getProductos())
                .stock(d.getStock().stream()
                        .filter(s -> Objects.equals(s.getSucursalId(), sucursalId)).toList())
                .alertas(d.getAlertas())
                .conteos(d.getConteos().stream()
                        .filter(c -> Objects.equals(c.getSucursalId(), sucursalId)).toList())
                .solicitudes(d.getSolicitudes().stream()
                        .filter(s -> Objects.equals(s.getSucursalId(), sucursalId)).toList())
                .build();
    }

    private double porcentajeCuadratura(List<ConteoFisico> conteos) {
        if (conteos.isEmpty()) {
            return 0.0;
        }
        long sinDiferencia = conteos.stream().filter(c -> nz(c.getDiferencia()) == 0).count();
        return redondear(sinDiferencia * 100.0 / conteos.size(), 1);
    }

    private String estadoCapacidad(double porcentaje) {
        if (porcentaje >= 90) {
            return "CRITICO";
        }
        return (porcentaje >= 75) ? "ALERTA" : "OK";
    }

    private Map<String, Producto> indexarProductos(DatosReporte d) {
        Map<String, Producto> mapa = new HashMap<>();
        for (Producto p : d.getProductos()) {
            if (p.getSku() != null) {
                mapa.put(clave(p.getSku()), p);
            }
        }
        return mapa;
    }

    private List<InventarioSucursal> stockDe(DatosReporte d, Long sucursalId) {
        return d.getStock().stream()
                .filter(s -> Objects.equals(s.getSucursalId(), sucursalId))
                .toList();
    }

    private EstadoStock estadoDe(int cantidad, Producto producto) {
        if (cantidad <= 0) {
            return EstadoStock.QUIEBRE;
        }
        int minimo = (producto != null && producto.getStockMinimo() != null) ? producto.getStockMinimo() : 0;
        return (cantidad < minimo) ? EstadoStock.BAJO_MINIMO : EstadoStock.OK;
    }

    private NivelOcupacion nivelDe(double porcentaje) {
        if (porcentaje >= 90) {
            return NivelOcupacion.CRITICA;
        }
        return (porcentaje >= 75) ? NivelOcupacion.ALTA : NivelOcupacion.NORMAL;
    }

    private long mermaUnidades(List<ConteoFisico> conteos) {
        return conteos.stream()
                .filter(c -> nz(c.getDiferencia()) < 0)
                .mapToLong(c -> -nz(c.getDiferencia()))
                .sum();
    }

    private double mermaValorizada(List<ConteoFisico> conteos, Map<String, Producto> productos) {
        return conteos.stream()
                .filter(c -> nz(c.getDiferencia()) < 0)
                .mapToDouble(c -> -nz(c.getDiferencia()) * valorDe(productos.get(clave(c.getSku()))))
                .sum();
    }

    private double descalceAbsolutoValorizado(List<ConteoFisico> conteos, Map<String, Producto> productos) {
        return conteos.stream()
                .filter(c -> nz(c.getDiferencia()) != 0)
                .mapToDouble(c -> Math.abs(nz(c.getDiferencia())) * valorDe(productos.get(clave(c.getSku()))))
                .sum();
    }

    private <T> List<T> filtrar(List<T> lista, Function<T, LocalDateTime> fecha, Predicate<LocalDateTime> periodo) {
        return lista.stream()
                .filter(x -> fecha.apply(x) != null && periodo.test(fecha.apply(x)))
                .toList();
    }

    private boolean enAnio(LocalDateTime fecha, int anio) {
        return fecha.getYear() == anio;
    }

    private boolean enMes(LocalDateTime fecha, int anio, int mes) {
        return fecha.getYear() == anio && fecha.getMonthValue() == mes;
    }

    private String ubicacionTexto(Ubicacion u) {
        return u.getZona() + "/" + u.getPasillo() + "/" + u.getEstante() + "/" + u.getNivel();
    }

    private double valorDe(Producto producto) {
        return (producto != null && producto.getValor() != null) ? producto.getValor() : 0.0;
    }

    private String clave(String sku) {
        return (sku == null) ? "" : sku.trim().toUpperCase();
    }

    private int nz(Integer valor) {
        return (valor == null) ? 0 : valor;
    }

    private double redondear(double valor, int decimales) {
        double factor = Math.pow(10, decimales);
        return Math.round(valor * factor) / factor;
    }
}
