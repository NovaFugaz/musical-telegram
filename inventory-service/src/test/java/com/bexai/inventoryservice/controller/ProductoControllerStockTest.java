package com.bexai.inventoryservice.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bexai.inventoryservice.dto.PageResponse;
import com.bexai.inventoryservice.dto.ProductoRequest;
import com.bexai.inventoryservice.dto.ProductoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.dto.ProductoUpdateRequest;
import com.bexai.inventoryservice.enums.UnidadMedida;
import com.bexai.inventoryservice.exception.GlobalExceptionHandler;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.service.ProductoService;

@ExtendWith(MockitoExtension.class)
class ProductoControllerStockTest {

    @Mock
    private ProductoService productoService;

    @InjectMocks
    private ProductoController productoController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(productoController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ProductoResponse productoConStock() {
        return ProductoResponse.builder()
                .sku("SKU-7704219")
                .ean13("7801234567890")
                .nombre("Esmeril Angular 850W Dewalt")
                .unidadMedida(UnidadMedida.UN)
                .valor(148420.0)
                .stockMinimo(10)
                .activo(true)
                .sucursalId(1L)
                .stockTienda(25)
                .pasillo("B-04")
                .estante("3")
                .nivel("2")
                .zona("Principal")
                .build();
    }

    // ---------------- GET con sucursalId ----------------

    @Test
    void obtenerPorSku_ConSucursal_IncluyeStockYUbicacion() throws Exception {
        when(productoService.obtenerPorSku("SKU-7704219", 1L)).thenReturn(productoConStock());

        mockMvc.perform(get("/api/productos/SKU-7704219").param("sucursalId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SKU-7704219"))
                .andExpect(jsonPath("$.sucursalId").value(1))
                .andExpect(jsonPath("$.stockTienda").value(25))
                .andExpect(jsonPath("$.pasillo").value("B-04"))
                .andExpect(jsonPath("$.estante").value("3"))
                .andExpect(jsonPath("$.nivel").value("2"))
                .andExpect(jsonPath("$.zona").value("Principal"));
    }

    @Test
    void obtenerPorSku_SinSucursal_NoIncluyeCamposDeStock() throws Exception {
        ProductoResponse simple = ProductoResponse.builder()
                .sku("SKU-7704219").nombre("Esmeril").activo(true).build();
        when(productoService.obtenerPorSku("SKU-7704219")).thenReturn(simple);

        mockMvc.perform(get("/api/productos/SKU-7704219"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SKU-7704219"))
                .andExpect(jsonPath("$.stockTienda").doesNotExist())
                .andExpect(jsonPath("$.sucursalId").doesNotExist())
                .andExpect(jsonPath("$.pasillo").doesNotExist());
    }

    @Test
    void obtenerPorCodigo_ConSucursal_Retorna200() throws Exception {
        when(productoService.obtenerPorCodigo("7801234567890", 1L)).thenReturn(productoConStock());

        mockMvc.perform(get("/api/productos/codigo/7801234567890").param("sucursalId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockTienda").value(25));
    }

    @Test
    void listar_ConSucursal_Retorna200() throws Exception {
        PageResponse<ProductoResponse> pagina = new PageResponse<>(List.of(productoConStock()), 0, 20, 1L, 1);
        when(productoService.listar("", 0, 20, 1L)).thenReturn(pagina);

        mockMvc.perform(get("/api/productos").param("sucursalId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].stockTienda").value(25))
                .andExpect(jsonPath("$.content[0].zona").value("Principal"));
    }

    // ---------------- POST con stock ----------------

    @Test
    void crear_ConStockYSucursal_Retorna201() throws Exception {
        String body = """
                {
                  "sku": "SKU-9999001",
                  "ean13": "7801111111111",
                  "nombre": "Martillo 16oz",
                  "unidadMedida": "UN",
                  "valor": 9990,
                  "stockMinimo": 10,
                  "activo": true,
                  "sucursalId": 1,
                  "stockTienda": 12,
                  "pasillo": "B-04",
                  "estante": "3",
                  "nivel": "2",
                  "zona": "Principal"
                }
                """;
        ProductoResponse creado = productoConStock();
        creado.setSku("SKU-9999001");
        creado.setStockTienda(12);
        when(productoService.crear(any(ProductoRequest.class))).thenReturn(creado);

        mockMvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-9999001"))
                .andExpect(jsonPath("$.stockTienda").value(12));

        ArgumentCaptor<ProductoRequest> captor = ArgumentCaptor.forClass(ProductoRequest.class);
        verify(productoService).crear(captor.capture());
        assertEquals(1L, captor.getValue().getSucursalId());
        assertEquals(12, captor.getValue().getStockTienda());
        assertEquals("B-04", captor.getValue().getPasillo());
        assertEquals("Principal", captor.getValue().getZona());
    }

    @Test
    void crear_StockTiendaNegativo_Retorna400() throws Exception {
        String body = """
                {
                  "sku": "SKU-9999001",
                  "nombre": "Martillo 16oz",
                  "unidadMedida": "UN",
                  "valor": 9990,
                  "stockMinimo": 10,
                  "sucursalId": 1,
                  "stockTienda": -1
                }
                """;
        mockMvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details", hasItem("El stock de tienda no puede ser negativo")));
        verifyNoInteractions(productoService);
    }

    // ---------------- PUT con activo ----------------

    @Test
    void actualizar_ConActivo_PasaElCampoAlServicio() throws Exception {
        String body = """
                {
                  "nombre": "Martillo 20oz",
                  "unidadMedida": "UN",
                  "valor": 11990,
                  "stockMinimo": 8,
                  "activo": false
                }
                """;
        ProductoResponse resp = ProductoResponse.builder().sku("SKU-9999001").activo(false).build();
        when(productoService.actualizar(eq("SKU-9999001"), any(ProductoUpdateRequest.class))).thenReturn(resp);

        mockMvc.perform(put("/api/productos/SKU-9999001").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        ArgumentCaptor<ProductoUpdateRequest> captor = ArgumentCaptor.forClass(ProductoUpdateRequest.class);
        verify(productoService).actualizar(eq("SKU-9999001"), captor.capture());
        assertFalse(captor.getValue().getActivo());
    }

    // ---------------- PATCH /{sku}/stock ----------------

    @Test
    void actualizarStock_Valido_Retorna200() throws Exception {
        ProductoResponse resp = productoConStock();
        when(productoService.actualizarStock(eq("SKU-7704219"), any(ProductoStockRequest.class))).thenReturn(resp);

        mockMvc.perform(patch("/api/productos/SKU-7704219/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sucursalId\": 1, \"nuevoStock\": 25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SKU-7704219"))
                .andExpect(jsonPath("$.stockTienda").value(25))
                .andExpect(jsonPath("$.sucursalId").value(1));

        ArgumentCaptor<ProductoStockRequest> captor = ArgumentCaptor.forClass(ProductoStockRequest.class);
        verify(productoService).actualizarStock(eq("SKU-7704219"), captor.capture());
        assertEquals(1L, captor.getValue().getSucursalId());
        assertEquals(25, captor.getValue().getNuevoStock());
    }

    @Test
    void actualizarStock_StockNegativo_Retorna400() throws Exception {
        mockMvc.perform(patch("/api/productos/SKU-7704219/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sucursalId\": 1, \"nuevoStock\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem("El stock no puede ser negativo")));
        verifyNoInteractions(productoService);
    }

    @Test
    void actualizarStock_SinSucursal_Retorna400() throws Exception {
        mockMvc.perform(patch("/api/productos/SKU-7704219/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nuevoStock\": 5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem("El id de la sucursal es obligatorio")));
        verifyNoInteractions(productoService);
    }

    @Test
    void actualizarStock_ProductoNoExiste_Retorna404() throws Exception {
        when(productoService.actualizarStock(eq("SKU-NOEXISTE"), any(ProductoStockRequest.class)))
                .thenThrow(new RecursoNoEncontradoException("Producto no encontrado: SKU-NOEXISTE"));

        mockMvc.perform(patch("/api/productos/SKU-NOEXISTE/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sucursalId\": 1, \"nuevoStock\": 5}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Producto no encontrado: SKU-NOEXISTE"));
    }

    // ---------------- DELETE /{sku} ----------------

    @Test
    void eliminar_Existente_Retorna204() throws Exception {
        mockMvc.perform(delete("/api/productos/SKU-9999001"))
                .andExpect(status().isNoContent());
        verify(productoService).eliminar("SKU-9999001");
    }

    @Test
    void eliminar_NoExiste_Retorna404() throws Exception {
        doThrow(new RecursoNoEncontradoException("Producto no encontrado: SKU-NOEXISTE"))
                .when(productoService).eliminar("SKU-NOEXISTE");

        mockMvc.perform(delete("/api/productos/SKU-NOEXISTE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}