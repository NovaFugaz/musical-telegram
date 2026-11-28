package com.bexai.reportservice.service;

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

import com.bexai.reportservice.client.CatalogProductoDto;
import com.bexai.reportservice.client.InventoryConteoDto;
import com.bexai.reportservice.client.InventoryStockDto;
import com.bexai.reportservice.client.InventoryUbicacionDto;
import com.bexai.reportservice.dto.BalanceAnioVsMesResponse;
import com.bexai.reportservice.dto.CapacidadCentroResponse;
import com.bexai.reportservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.reportservice.dto.ReporteItemTiendaResponse;
import com.bexai.reportservice.enums.EstadoStock;
import com.bexai.reportservice.enums.NivelOcupacion;
import com.bexai.reportservice.dto.DatosReporte;
import com.bexai.reportservice.repository.ReporteRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReporteGerencialService {

    private static final Set<String> SEVERIDADES_CRITICAS = Set.of("QUIEBRE_CRITICO", "STOCK_CRITICO_INMINENTE");
    private static final Locale LOCALE_CL = Locale.of("es", "CL");

    private final ReporteRepository reporteRepository;

    @Value("${report.capacidad.default-unidades:200}")
    private long capacidadPorDefecto;

    public ReporteGerencialSummaryResponse summary() {
        return summary(reporteRepository.cargarDatos());
    }

    public List<CapacidadCentroResponse> capacidadCentros() {
        return capacidadCentros(reporteRepository.cargarDatos());
    }

    public List<ReporteItemTiendaResponse> tiendas() {
        return tiendas(reporteRepository.cargarDatos());
    }

    public BalanceAnioVsMesResponse balance() {
        return balance(reporteRepository.cargarDatos());
    }

    public ReporteGerencialSummaryResponse summary(DatosReporte d) {
        Map<String, CatalogProductoDto> productos = indexarProductos(d);
        LocalDate hoy = LocalDate.now();

        long unidades = 0;
        double valorTotal = 0;
        int quiebres = 0;
        int bajoMinimo = 0;

        for (InventoryStockDto s : d.getStock()) {
            int cantidad = nz(s.getStockTienda());
            CatalogProductoDto producto = productos.get(clave(s.getSku()));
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

        List<InventoryConteoDto> conteosMes = filtrar(d.getConteos(), InventoryConteoDto::getFechaHora,
                f -> enMes(f, hoy.getYear(), hoy.getMonthValue()));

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
                .generadoEn(LocalDateTime.now())
                .build();
    }

    public List<CapacidadCentroResponse> capacidadCentros(DatosReporte d) {
        return d.getSucursales().stream()
                .map(sucursal -> {
                    List<InventoryStockDto> stock = stockDe(d, sucursal.getIdSucursal());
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
                            .build();
                })
                .sorted(Comparator.comparing(CapacidadCentroResponse::getPorcentajeOcupacion, Comparator.reverseOrder()))
                .toList();
    }

    public List<ReporteItemTiendaResponse> tiendas(DatosReporte d) {
        Map<String, CatalogProductoDto> productos = indexarProductos(d);
        LocalDate hoy = LocalDate.now();

        return d.getSucursales().stream()
                .map(sucursal -> {
                    Long id = sucursal.getIdSucursal();
                    List<InventoryStockDto> stock = stockDe(d, id);

                    long unidades = 0;
                    double valor = 0;
                    int quiebres = 0;
                    int bajoMinimo = 0;
                    for (InventoryStockDto s : stock) {
                        int cantidad = nz(s.getStockTienda());
                        CatalogProductoDto producto = productos.get(clave(s.getSku()));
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

                    List<InventoryConteoDto> conteosMes = filtrar(
                            d.getConteos().stream().filter(c -> Objects.equals(c.getSucursalId(), id)).toList(),
                            InventoryConteoDto::getFechaHora,
                            f -> enMes(f, hoy.getYear(), hoy.getMonthValue()));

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
                            .mermaValorizadaMes(redondear(mermaValorizada(conteosMes, productos), 2))
                            .build();
                })
                .sorted(Comparator.comparing(ReporteItemTiendaResponse::getValorInventario, Comparator.reverseOrder()))
                .toList();
    }

    public BalanceAnioVsMesResponse balance(DatosReporte d) {
        Map<String, CatalogProductoDto> productos = indexarProductos(d);
        LocalDate hoy = LocalDate.now();
        int anio = hoy.getYear();
        int mes = hoy.getMonthValue();

        List<InventoryConteoDto> conteosAnio = filtrar(d.getConteos(), InventoryConteoDto::getFechaHora, f -> enAnio(f, anio));
        List<InventoryConteoDto> conteosMes = filtrar(conteosAnio, InventoryConteoDto::getFechaHora, f -> enMes(f, anio, mes));

        int alertasAnio = filtrar(d.getAlertas(), a -> a.getFechaHora(), f -> enAnio(f, anio)).size();
        int alertasMes = filtrar(d.getAlertas(), a -> a.getFechaHora(), f -> enMes(f, anio, mes)).size();
        int solicitudesAnio = filtrar(d.getSolicitudes(), s -> s.getFechaHora(), f -> enAnio(f, anio)).size();
        int solicitudesMes = filtrar(d.getSolicitudes(), s -> s.getFechaHora(), f -> enMes(f, anio, mes)).size();

        double mermaAnio = mermaValorizada(conteosAnio, productos);
        double mermaMes = mermaValorizada(conteosMes, productos);
        double porcentaje = (mermaAnio > 0) ? redondear(mermaMes * 100.0 / mermaAnio, 1) : 0.0;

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
                .alertasAnio(alertasAnio)
                .alertasMes(alertasMes)
                .solicitudesAnio(solicitudesAnio)
                .solicitudesMes(solicitudesMes)
                .porcentajeMermaMesSobreAnio(porcentaje)
                .build();
    }

    private Map<String, CatalogProductoDto> indexarProductos(DatosReporte d) {
        Map<String, CatalogProductoDto> mapa = new HashMap<>();
        for (CatalogProductoDto p : d.getProductos()) {
            if (p.getSku() != null) {
                mapa.put(clave(p.getSku()), p);
            }
        }
        return mapa;
    }

    private List<InventoryStockDto> stockDe(DatosReporte d, Long sucursalId) {
        return d.getStock().stream()
                .filter(s -> Objects.equals(s.getSucursalId(), sucursalId))
                .toList();
    }

    private EstadoStock estadoDe(int cantidad, CatalogProductoDto producto) {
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

    private long mermaUnidades(List<InventoryConteoDto> conteos) {
        return conteos.stream()
                .filter(c -> nz(c.getDiferencia()) < 0)
                .mapToLong(c -> -nz(c.getDiferencia()))
                .sum();
    }

    private double mermaValorizada(List<InventoryConteoDto> conteos, Map<String, CatalogProductoDto> productos) {
        return conteos.stream()
                .filter(c -> nz(c.getDiferencia()) < 0)
                .mapToDouble(c -> -nz(c.getDiferencia()) * valorDe(productos.get(clave(c.getSku()))))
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

    private String ubicacionTexto(InventoryUbicacionDto u) {
        return u.getZona() + "/" + u.getPasillo() + "/" + u.getEstante() + "/" + u.getNivel();
    }

    private double valorDe(CatalogProductoDto producto) {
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