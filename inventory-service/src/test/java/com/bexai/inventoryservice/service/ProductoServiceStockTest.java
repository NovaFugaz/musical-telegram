package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.ProductoRequest;
import com.bexai.inventoryservice.dto.ProductoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.enums.UnidadMedida;
import com.bexai.inventoryservice.exception.RecursoDuplicadoException;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.Ubicacion;
import com.bexai.inventoryservice.repository.InventarioSucursalRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;
import com.bexai.inventoryservice.repository.SucursalRepository;

@ExtendWith(MockitoExtension.class)
class ProductoServiceStockTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private InventarioSucursalRepository inventarioRepository;

    @Mock
    private SucursalRepository sucursalRepository;

    @InjectMocks
    private ProductoService productoService;

    private Producto producto;

    @BeforeEach
    void setUp() {
        producto = new Producto();
        producto.setId(1L);
        producto.setSku("SKU-1");
        producto.setEan13("7801234567890");
        producto.setNombre("Esmeril");
        producto.setUnidadMedida(UnidadMedida.UN);
        producto.setValor(1000.0);
        producto.setStockMinimo(5);
        producto.setActivo(true);
    }

    private ProductoRequest requestNuevo() {
        ProductoRequest r = new ProductoRequest();
        r.setSku("SKU-NEW");
        r.setEan13("7801111111111");
        r.setNombre("Martillo");
        r.setUnidadMedida(UnidadMedida.UN);
        r.setValor(9990.0);
        r.setStockMinimo(10);
        return r;
    }

    // ---------------- crear ----------------

    @Test
    void crear_ConSucursal_CreaFilaDeStockConDefaults() {
        ProductoRequest request = requestNuevo();
        request.setSucursalId(1L);
        request.setStockTienda(12);
        request.setPasillo("B-04");
        request.setZona("Principal");

        when(sucursalRepository.existsById(1L)).thenReturn(true);
        when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));
        when(inventarioRepository.save(any(InventarioSucursal.class))).thenAnswer(i -> i.getArgument(0));

        ProductoResponse response = productoService.crear(request);

        assertEquals("SKU-NEW", response.getSku());
        assertEquals(1L, response.getSucursalId());
        assertEquals(12, response.getStockTienda());
        assertEquals("B-04", response.getPasillo());
        assertEquals("Principal", response.getZona());
        assertEquals("1", response.getEstante());   // default
        assertEquals("1", response.getNivel());     // default

        ArgumentCaptor<InventarioSucursal> captor = ArgumentCaptor.forClass(InventarioSucursal.class);
        verify(inventarioRepository).save(captor.capture());
        assertEquals("SKU-NEW", captor.getValue().getSku());
        assertEquals(1L, captor.getValue().getSucursalId());
        assertEquals(12, captor.getValue().getStockTienda());
    }

    @Test
    void crear_SinSucursal_NoTocaStock() {
        when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

        ProductoResponse response = productoService.crear(requestNuevo());

        assertNull(response.getStockTienda());
        assertNull(response.getSucursalId());
        assertEquals(true, response.getActivo());
        verifyNoInteractions(inventarioRepository, sucursalRepository);
    }

    @Test
    void crear_SucursalInexistente_Lanza404YNoGuarda() {
        ProductoRequest request = requestNuevo();
        request.setSucursalId(99L);
        when(sucursalRepository.existsById(99L)).thenReturn(false);

        assertThrows(RecursoNoEncontradoException.class, () -> productoService.crear(request));

        verify(productoRepository, never()).save(any(Producto.class));
        verify(inventarioRepository, never()).save(any(InventarioSucursal.class));
    }

    @Test
    void crear_SkuDuplicado_Lanza409() {
        when(productoRepository.existsBySkuIgnoreCase("SKU-NEW")).thenReturn(true);

        assertThrows(RecursoDuplicadoException.class, () -> productoService.crear(requestNuevo()));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    void crear_EanDuplicado_Lanza409() {
        when(productoRepository.existsByEan13("7801111111111")).thenReturn(true);

        assertThrows(RecursoDuplicadoException.class, () -> productoService.crear(requestNuevo()));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    // ---------------- actualizarStock ----------------

    @Test
    void actualizarStock_FilaNoExiste_LaCreaConUbicacionPorDefecto() {
        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));
        when(sucursalRepository.existsById(1L)).thenReturn(true);
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-1", 1L)).thenReturn(Optional.empty());
        when(inventarioRepository.save(any(InventarioSucursal.class))).thenAnswer(i -> i.getArgument(0));

        ProductoStockRequest request = new ProductoStockRequest();
        request.setSucursalId(1L);
        request.setNuevoStock(25);

        ProductoResponse response = productoService.actualizarStock("SKU-1", request);

        assertEquals(25, response.getStockTienda());
        assertEquals(1L, response.getSucursalId());
        assertEquals("General", response.getZona());
        assertEquals("P-01", response.getPasillo());

        ArgumentCaptor<InventarioSucursal> captor = ArgumentCaptor.forClass(InventarioSucursal.class);
        verify(inventarioRepository).save(captor.capture());
        assertEquals("SKU-1", captor.getValue().getSku());
        assertEquals(25, captor.getValue().getStockTienda());
    }

    @Test
    void actualizarStock_FilaExiste_ActualizaSoloElStock() {
        InventarioSucursal existente = new InventarioSucursal();
        existente.setId(7L);
        existente.setSku("SKU-1");
        existente.setSucursalId(1L);
        existente.setStockTienda(3);
        existente.setUbicacion(new Ubicacion("Principal", "B-04", "3", "2"));

        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));
        when(sucursalRepository.existsById(1L)).thenReturn(true);
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-1", 1L)).thenReturn(Optional.of(existente));
        when(inventarioRepository.save(any(InventarioSucursal.class))).thenAnswer(i -> i.getArgument(0));

        ProductoStockRequest request = new ProductoStockRequest();
        request.setSucursalId(1L);
        request.setNuevoStock(0);

        ProductoResponse response = productoService.actualizarStock("SKU-1", request);

        assertEquals(0, response.getStockTienda());
        assertEquals("B-04", response.getPasillo());   // ubicación intacta
        assertEquals("Principal", response.getZona());
    }

    @Test
    void actualizarStock_ProductoNoExiste_Lanza404() {
        when(productoRepository.findBySkuIgnoreCase("SKU-X")).thenReturn(Optional.empty());

        ProductoStockRequest request = new ProductoStockRequest();
        request.setSucursalId(1L);
        request.setNuevoStock(5);

        assertThrows(RecursoNoEncontradoException.class, () -> productoService.actualizarStock("SKU-X", request));
        verifyNoInteractions(inventarioRepository);
    }

    @Test
    void actualizarStock_SucursalNoExiste_Lanza404() {
        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));
        when(sucursalRepository.existsById(99L)).thenReturn(false);

        ProductoStockRequest request = new ProductoStockRequest();
        request.setSucursalId(99L);
        request.setNuevoStock(5);

        assertThrows(RecursoNoEncontradoException.class, () -> productoService.actualizarStock("SKU-1", request));
        verify(inventarioRepository, never()).save(any(InventarioSucursal.class));
    }

    // ---------------- eliminar (baja lógica) ----------------

    @Test
    void eliminar_Existente_MarcaInactivo() {
        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));

        productoService.eliminar("SKU-1");

        assertFalse(producto.getActivo());
        verify(productoRepository).save(producto);
    }

    @Test
    void eliminar_YaInactivo_EsIdempotenteYNoGuarda() {
        producto.setActivo(false);
        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));

        productoService.eliminar("SKU-1");

        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    void eliminar_NoExiste_Lanza404() {
        when(productoRepository.findBySkuIgnoreCase("SKU-X")).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> productoService.eliminar("SKU-X"));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    // ---------------- lecturas con sucursalId ----------------

    @Test
    void obtenerPorSku_ConSucursal_AgregaStockYUbicacion() {
        InventarioSucursal inv = new InventarioSucursal();
        inv.setSku("SKU-1");
        inv.setSucursalId(1L);
        inv.setStockTienda(24);
        inv.setUbicacion(new Ubicacion("Principal", "B-04", "3", "2"));

        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-1", 1L)).thenReturn(Optional.of(inv));

        ProductoResponse response = productoService.obtenerPorSku("SKU-1", 1L);

        assertEquals(24, response.getStockTienda());
        assertEquals("B-04", response.getPasillo());
        assertEquals(1L, response.getSucursalId());
    }

    @Test
    void obtenerPorSku_ConSucursalSinFila_DevuelveSoloSucursalId() {
        when(productoRepository.findBySkuIgnoreCase("SKU-1")).thenReturn(Optional.of(producto));
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-1", 2L)).thenReturn(Optional.empty());

        ProductoResponse response = productoService.obtenerPorSku("SKU-1", 2L);

        assertEquals(2L, response.getSucursalId());
        assertNull(response.getStockTienda());
        assertNull(response.getPasillo());
    }
}