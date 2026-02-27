package org.example.ej3.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.example.ej3.JPAUtil;
import org.example.ej3.model.Autor;
import org.example.ej3.model.Editorial;
import org.example.ej3.model.Libro;
import org.example.ej3.repository.RepositoryAutor;
import org.example.ej3.repository.RepositoryEditorial;
import org.example.ej3.repository.RepositoryLibro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link Service} using Mockito @Mock and @Spy.
 *
 * Strategy:
 *  - JPAUtil is a static factory; we use MockedStatic to intercept getEntityManager().
 *  - Repositories are injected via @Spy so we can stub individual methods while
 *    keeping real implementations for un-stubbed ones.
 *  - EntityManager and EntityTransaction are @Mock-ed to avoid any real DB access.
 */
@ExtendWith(MockitoExtension.class)
class ServiceTest {

    // ------------------------------------------------------------------ mocks
    @Mock
    private EntityManager em;

    @Mock
    private EntityTransaction tx;

    // Spy on real repository objects so we can stub findById / persist etc.
    @Spy
    private RepositoryEditorial repositoryEditorial;

    @Spy
    private RepositoryLibro repositoryLibro;

    @Spy
    private RepositoryAutor repositoryAutor;

    // The service under test – a spy so we can stub internal calls when needed
    @Spy
    private Service service;

    // ---------------------------------------------------------------- helpers
    private MockedStatic<JPAUtil> jpaUtilMock;

    @BeforeEach
    void setUp() {
        // Intercept every JPAUtil.getEntityManager() call in the test
        jpaUtilMock = mockStatic(JPAUtil.class);
        jpaUtilMock.when(JPAUtil::getEntityManager).thenReturn(em);
        when(em.getTransaction()).thenReturn(tx);
    }

    // Must close the static mock after each test to avoid leaking between tests
    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        jpaUtilMock.close();
    }

    // ======================================================================
    //  Model Tests
    // ======================================================================

    @Nested
    @DisplayName("Editorial model")
    class EditorialModelTest {

        @Test
        @DisplayName("Constructor sets nombre and pais, libros list is empty")
        void constructor_setsFields() {
            Editorial e = new Editorial("Planeta", "España");
            assertEquals("Planeta", e.getNombre());
            assertEquals("España", e.getPais());  // NOTE: setPais() is currently a no-op (bug)
            assertNotNull(e.getLibros());
            assertTrue(e.getLibros().isEmpty());
        }

        @Test
        @DisplayName("setNombre updates the name")
        void setNombre_updates() {
            Editorial e = new Editorial("Old", "España");
            e.setNombre("New");
            assertEquals("New", e.getNombre());
        }

        /**
         * This test documents a known bug: setPais() has an empty body,
         * so the field is never updated after construction.
         */
        @Test
        @DisplayName("BUG: setPais() is a no-op — field not updated after construction")
        void setPais_isNoOp_bug() {
            Editorial e = new Editorial("Planeta", "España");
            e.setPais("Francia");
            // Because of the bug the value stays "España"
            assertEquals("España", e.getPais(),
                    "setPais() body is empty — this is a known bug");
        }

        @Test
        @DisplayName("setLibros and getLibros round-trip")
        void setGetLibros() {
            Editorial e = new Editorial("Planeta", "España");
            List<Libro> libros = new ArrayList<>();
            libros.add(new Libro("L1", "111", 9.99, e));
            e.setLibros(libros);
            assertEquals(1, e.getLibros().size());
        }

        @Test
        @DisplayName("setId / getId round-trip")
        void setGetId() {
            Editorial e = new Editorial("Test", "Test");
            e.setId(42L);
            assertEquals(42L, e.getId());
        }
    }

    @Nested
    @DisplayName("Libro model")
    class LibroModelTest {

        @Test
        @DisplayName("Constructor sets all fields correctly")
        void constructor_setsFields() {
            Editorial ed = new Editorial("Ed", "País");
            Libro l = new Libro("Java", "9780", 29.99, ed);
            assertEquals("Java", l.getTitulo());
            assertEquals("9780", l.getIsbn());
            assertEquals(29.99, l.getPrecio(), 0.001);
            assertSame(ed, l.getEditorial());
        }

        @Test
        @DisplayName("Setters update all fields")
        void setters_updateFields() {
            Libro l = new Libro();
            l.setId(1L);
            l.setTitulo("New Title");
            l.setIsbn("0000");
            l.setPrecio(5.0);
            Editorial ed = new Editorial("X", "Y");
            l.setEditorial(ed);
            List<Autor> autores = new ArrayList<>();
            l.setAutores(autores);

            assertEquals(1L, l.getId());
            assertEquals("New Title", l.getTitulo());
            assertEquals("0000", l.getIsbn());
            assertEquals(5.0, l.getPrecio(), 0.001);
            assertSame(ed, l.getEditorial());
            assertSame(autores, l.getAutores());
        }
    }

    @Nested
    @DisplayName("Autor model")
    class AutorModelTest {

        @Test
        @DisplayName("Setters and getters work correctly")
        void settersAndGetters() {
            Autor a = new Autor();
            a.setId(10L);
            a.setNombre("Gabriel García Márquez");
            a.setNacionalidad("Colombiana");
            List<Libro> libros = new ArrayList<>();
            a.setLibros(libros);

            assertEquals(10L, a.getId());
            assertEquals("Gabriel García Márquez", a.getNombre());
            assertEquals("Colombiana", a.getNacionalidad());
            assertSame(libros, a.getLibros());
        }
    }

    // ======================================================================
    //  Repository Tests (using real objects with mocked EntityManager)
    // ======================================================================

    @Nested
    @DisplayName("RepositoryEditorial")
    class RepositoryEditorialTest {

        @Test
        @DisplayName("findById delegates to em.find")
        void findById_delegates() {
            Editorial expected = new Editorial("Ed", "País");
            when(em.find(Editorial.class, 1L)).thenReturn(expected);

            Editorial result = repositoryEditorial.findById(em, 1L);

            assertSame(expected, result);
            verify(em).find(Editorial.class, 1L);
        }

        @Test
        @DisplayName("persist delegates to em.persist")
        void persist_delegates() {
            Editorial e = new Editorial("Ed", "País");
            repositoryEditorial.persist(em, e);
            verify(em).persist(e);
        }

        @Test
        @DisplayName("merge delegates to em.merge and returns merged entity")
        void merge_delegates() {
            Editorial e = new Editorial("Ed", "País");
            when(em.merge(e)).thenReturn(e);

            Editorial result = repositoryEditorial.merge(em, e);

            assertSame(e, result);
            verify(em).merge(e);
        }

        @Test
        @DisplayName("remove delegates to em.remove")
        void remove_delegates() {
            Editorial e = new Editorial("Ed", "País");
            repositoryEditorial.remove(em, e);
            verify(em).remove(e);
        }
    }

    @Nested
    @DisplayName("RepositoryLibro")
    class RepositoryLibroTest {

        @Test
        @DisplayName("findById delegates to em.find")
        void findById_delegates() {
            Libro expected = new Libro("L", "1", 1.0, null);
            when(em.find(Libro.class, 5L)).thenReturn(expected);

            Libro result = repositoryLibro.findById(em, 5L);

            assertSame(expected, result);
        }

        @Test
        @DisplayName("persist delegates to em.persist")
        void persist_delegates() {
            Libro l = new Libro("L", "1", 1.0, null);
            repositoryLibro.persist(em, l);
            verify(em).persist(l);
        }

        @Test
        @DisplayName("merge returns merged entity")
        void merge_returns() {
            Libro l = new Libro("L", "1", 1.0, null);
            when(em.merge(l)).thenReturn(l);
            assertSame(l, repositoryLibro.merge(em, l));
        }

        @Test
        @DisplayName("remove delegates to em.remove")
        void remove_delegates() {
            Libro l = new Libro("L", "1", 1.0, null);
            repositoryLibro.remove(em, l);
            verify(em).remove(l);
        }
    }

    @Nested
    @DisplayName("RepositoryAutor")
    class RepositoryAutorTest {

        @Test
        @DisplayName("findById delegates to em.find")
        void findById_delegates() {
            Autor a = new Autor();
            when(em.find(Autor.class, 7L)).thenReturn(a);
            assertSame(a, repositoryAutor.findById(em, 7L));
        }

        @Test
        @DisplayName("persist delegates to em.persist")
        void persist_delegates() {
            Autor a = new Autor();
            repositoryAutor.persist(em, a);
            verify(em).persist(a);
        }

        @Test
        @DisplayName("merge returns merged entity")
        void merge_returns() {
            Autor a = new Autor();
            when(em.merge(a)).thenReturn(a);
            assertSame(a, repositoryAutor.merge(em, a));
        }

        @Test
        @DisplayName("remove delegates to em.remove")
        void remove_delegates() {
            Autor a = new Autor();
            repositoryAutor.remove(em, a);
            verify(em).remove(a);
        }
    }

    // ======================================================================
    //  Service Tests
    // ======================================================================

    @Nested
    @DisplayName("Service.listaLibrosEditorial")
    class ListaLibrosEditorialTest {

        @Test
        @DisplayName("Returns the list of books for the found editorial")
        void returnsLibros() {
            Editorial ed = new Editorial("Ed", "País");
            List<Libro> libros = List.of(new Libro("L1", "1", 1.0, ed));
            ed.setLibros(new ArrayList<>(libros));

            when(em.find(Editorial.class, 1L)).thenReturn(ed);

            List<Libro> result = service.listaLibrosEditorial(1L);

            assertEquals(1, result.size());
            verify(em).close();
        }

        @Test
        @DisplayName("Returns empty list when editorial has no books")
        void returnsEmptyList() {
            Editorial ed = new Editorial("Ed", "País");
            when(em.find(Editorial.class, 2L)).thenReturn(ed);

            List<Libro> result = service.listaLibrosEditorial(2L);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }
    }

    @Nested
    @DisplayName("Service.buscarLibro")
    class BuscarLibroTest {

        @Test
        @DisplayName("Returns the libro found by id")
        void returnsLibro() {
            Libro l = new Libro("L1", "111", 9.0, null);
            when(em.find(Libro.class, 3L)).thenReturn(l);

            Libro result = service.buscarLibro(3L);

            assertSame(l, result);
        }

        @Test
        @DisplayName("Returns null when libro does not exist")
        void returnsNullWhenNotFound() {
            when(em.find(Libro.class, 99L)).thenReturn(null);

            Libro result = service.buscarLibro(99L);

            assertNull(result);
        }
    }

    @Nested
    @DisplayName("Service.addLibro")
    class AddLibroTest {

        /**
         * Documents a known bug: Editorial is constructed with List.of() which is
         * unmodifiable. Calling editorial.getLibros().add(libro) will throw
         * UnsupportedOperationException at runtime unless the list is replaced.
         */
        @Test
        @DisplayName("BUG: addLibro throws UnsupportedOperationException — Editorial.libros is unmodifiable")
        void addLibro_throwsOnUnmodifiableList() {
            Editorial ed = new Editorial("Ed", "País");
            ed.setId(1L);
            // The list from the constructor is List.of() — unmodifiable
            when(em.find(Editorial.class, 1L)).thenReturn(ed);

            Libro libro = new Libro("L", "0", 5.0, ed);

            assertThrows(UnsupportedOperationException.class,
                    () -> service.addLibro(1L, libro),
                    "Should throw because List.of() is unmodifiable — this is a bug in addLibro");
        }

        @Test
        @DisplayName("addLibro succeeds when editorial has a mutable list")
        void addLibro_succeedsWithMutableList() {
            Editorial ed = new Editorial("Ed", "País");
            ed.setId(1L);
            ed.setLibros(new ArrayList<>());   // replace with mutable list
            when(em.find(Editorial.class, 1L)).thenReturn(ed);

            Libro libro = new Libro("L", "0", 5.0, ed);
            service.addLibro(1L, libro);

            assertEquals(1, ed.getLibros().size());
            verify(tx).begin();
            verify(tx).commit();
            verify(em).close();
        }
    }

    @Nested
    @DisplayName("Service.addAutorALibro")
    class AddAutorALibroTest {

        @Test
        @DisplayName("Adds author to libro and calls merge")
        void addsAutorToLibro() {
            Autor autor = new Autor();
            autor.setId(1L);

            Libro libro = new Libro("L", "0", 5.0, null);
            libro.setId(2L);
            libro.setAutores(new ArrayList<>());

            when(em.find(Libro.class, 2L)).thenReturn(libro);
            when(em.find(Autor.class, 1L)).thenReturn(autor);
            when(em.merge(libro)).thenReturn(libro);

            service.addAutorALibro(1L, 2L);

            assertTrue(libro.getAutores().contains(autor));
            verify(em).merge(libro);
            verify(tx).commit();
        }

        /**
         * Documents that if Libro.autores is null (e.g. loaded from DB with no
         * authors and LAZY fetch), calling libro.getAutores().add() throws NPE.
         */
        @Test
        @DisplayName("BUG: addAutorALibro throws NPE when libro.getAutores() is null")
        void addAutorALibro_nullAutoresList_throwsNPE() {
            Autor autor = new Autor();
            autor.setId(1L);

            Libro libro = new Libro("L", "0", 5.0, null);
            libro.setId(2L);
            // autores is null — as it would be after a plain new Libro()
            // without setting the list
            libro.setAutores(null);

            when(em.find(Libro.class, 2L)).thenReturn(libro);
            when(em.find(Autor.class, 1L)).thenReturn(autor);

            assertThrows(NullPointerException.class,
                    () -> service.addAutorALibro(1L, 2L),
                    "Should throw NPE — libro.getAutores() is null (known bug)");
        }
    }

    @Nested
    @DisplayName("Service.addLibroConAutores")
    class AddLibroConAutoresTest {

        @Test
        @DisplayName("Persists libro then calls addAutorALibro for each autor id")
        void persistsLibroAndAddsAutores() {
            Editorial ed = new Editorial("Ed", "País");
            ed.setId(1L);
            when(em.find(Editorial.class, 1L)).thenReturn(ed);

            // We need em.persist to assign an id — simulate with a spy on Libro
            Libro libro = spy(new Libro("L", "0", 5.0, null));
            doReturn(10L).when(libro).getId();  // after persist the id is set

            // Stub addAutorALibro so the inner transaction doesn't re-run the whole path
            doNothing().when(service).addAutorALibro(anyLong(), anyLong());

            service.addLibroConAutores(1L, libro, List.of(2L, 3L));

            verify(em).persist(libro);
            verify(service).addAutorALibro(2L, 10L);
            verify(service).addAutorALibro(3L, 10L);
        }

        @Test
        @DisplayName("Works with empty autores list — only persists libro")
        void worksWithEmptyAutoresList() {
            Editorial ed = new Editorial("Ed", "País");
            ed.setId(1L);
            when(em.find(Editorial.class, 1L)).thenReturn(ed);

            Libro libro = new Libro("L", "0", 5.0, null);
            doNothing().when(service).addAutorALibro(anyLong(), anyLong());

            service.addLibroConAutores(1L, libro, List.of());

            verify(em).persist(libro);
            verify(service, never()).addAutorALibro(anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("Service.listarAutoresLibro")
    class ListarAutoresLibroTest {

        @Test
        @DisplayName("Calls getAutores on libro and closes em")
        void callsGetAutores() {
            List<Autor> autores = new ArrayList<>();
            Autor a = new Autor();
            a.setNombre("Cervantes");
            autores.add(a);

            Libro libro = spy(new Libro("L", "0", 5.0, null));
            doReturn(autores).when(libro).getAutores();

            when(em.find(Libro.class, 1L)).thenReturn(libro);

            service.listarAutoresLibro(1L);

            verify(libro).getAutores();
            verify(em).close();
        }
    }

    @Nested
    @DisplayName("Service.listarLibrosAutor")
    class ListarLibrosAutorTest {

        @Test
        @DisplayName("Calls getLibros on autor and closes em")
        void callsGetLibros() {
            List<Libro> libros = new ArrayList<>();
            libros.add(new Libro("L1", "1", 1.0, null));

            Autor autor = spy(new Autor());
            doReturn(libros).when(autor).getLibros();

            when(em.find(Autor.class, 5L)).thenReturn(autor);

            service.listarLibrosAutor(5L);

            verify(autor).getLibros();
            verify(em).close();
        }
    }

    @Nested
    @DisplayName("Service.crearDatosIniciales")
    class CrearDatosInicialesTest {

        @Test
        @DisplayName("Returns a non-null editorial id and triggers addLibro calls")
        void returnsEditorialId() {
            // Stub addLibro so it doesn't blow up on unmodifiable list
            doNothing().when(service).addLibro(anyLong(), any(Libro.class));
            // listaLibrosEditorial needs a return value
            doReturn(List.of()).when(service).listaLibrosEditorial(anyLong());

            // em.persist on Editorial should set its id via the real object —
            // but since GeneratedValue is handled by the DB we simulate by
            // capturing the argument and setting id manually
            doAnswer(invocation -> {
                Editorial ed = invocation.getArgument(0);
                ed.setId(1L);
                return null;
            }).when(em).persist(any(Editorial.class));

            Long id = service.crearDatosIniciales();

            assertNotNull(id);
            assertEquals(1L, id);
            verify(service, times(3)).addLibro(eq(1L), any(Libro.class));
        }

        @Test
        @DisplayName("The 3 libros created have the expected titles and ISBNs")
        void createsLibrosWithCorrectData() {
            doAnswer(invocation -> {
                Editorial ed = invocation.getArgument(0);
                ed.setId(1L);
                return null;
            }).when(em).persist(any(Editorial.class));

            // Capture each Libro passed to addLibro
            ArgumentCaptor<Libro> libroCaptor = ArgumentCaptor.forClass(Libro.class);
            doNothing().when(service).addLibro(anyLong(), libroCaptor.capture());
            doReturn(List.of()).when(service).listaLibrosEditorial(anyLong());

            service.crearDatosIniciales();

            List<Libro> captured = libroCaptor.getAllValues();
            assertEquals(3, captured.size());
            assertEquals("Libro 1", captured.get(0).getTitulo());
            assertEquals("123456",  captured.get(0).getIsbn());
            assertEquals("Libro 2", captured.get(1).getTitulo());
            assertEquals("654321",  captured.get(1).getIsbn());
            assertEquals("Libro 3", captured.get(2).getTitulo());
            assertEquals("987654",  captured.get(2).getIsbn());
        }

        @Test
        @DisplayName("crearDatosIniciales opens and commits a transaction for the editorial")
        void opensAndCommitsTransaction() {
            doAnswer(invocation -> {
                ((Editorial) invocation.getArgument(0)).setId(1L);
                return null;
            }).when(em).persist(any(Editorial.class));
            doNothing().when(service).addLibro(anyLong(), any(Libro.class));
            doReturn(List.of()).when(service).listaLibrosEditorial(anyLong());

            service.crearDatosIniciales();

            verify(tx).begin();
            verify(tx).commit();
            verify(em).close();
        }
    }

    // ======================================================================
    //  Default Constructor Tests
    // ======================================================================

    @Nested
    @DisplayName("Default constructors")
    class DefaultConstructorTests {

        @Test
        @DisplayName("Editorial default constructor — all fields null")
        void editorial_defaultConstructor() {
            Editorial e = new Editorial();
            assertNull(e.getId());
            assertNull(e.getNombre());
            assertNull(e.getPais());
            assertNull(e.getLibros());
        }

        @Test
        @DisplayName("Libro default constructor — numeric fields zero, references null")
        void libro_defaultConstructor() {
            Libro l = new Libro();
            assertNull(l.getId());
            assertNull(l.getTitulo());
            assertNull(l.getIsbn());
            assertEquals(0.0, l.getPrecio(), 0.001);
            assertNull(l.getEditorial());
            assertNull(l.getAutores());
        }

        @Test
        @DisplayName("Autor default constructor — all fields null")
        void autor_defaultConstructor() {
            Autor a = new Autor();
            assertNull(a.getId());
            assertNull(a.getNombre());
            assertNull(a.getNacionalidad());
            assertNull(a.getLibros());
        }
    }

    // ======================================================================
    //  Repository – null / not-found cases
    // ======================================================================

    @Nested
    @DisplayName("Repository findById — entity not found (returns null)")
    class RepositoryNotFoundTests {

        @Test
        @DisplayName("RepositoryEditorial.findById returns null when not found")
        void editorial_notFound() {
            when(em.find(Editorial.class, 999L)).thenReturn(null);
            assertNull(repositoryEditorial.findById(em, 999L));
        }

        @Test
        @DisplayName("RepositoryLibro.findById returns null when not found")
        void libro_notFound() {
            when(em.find(Libro.class, 999L)).thenReturn(null);
            assertNull(repositoryLibro.findById(em, 999L));
        }

        @Test
        @DisplayName("RepositoryAutor.findById returns null when not found")
        void autor_notFound() {
            when(em.find(Autor.class, 999L)).thenReturn(null);
            assertNull(repositoryAutor.findById(em, 999L));
        }
    }

    // ======================================================================
    //  buscarLibro — EntityManager leak bug
    // ======================================================================

    @Nested
    @DisplayName("Service.buscarLibro — EntityManager lifecycle")
    class BuscarLibroEmLifecycleTest {

        /**
         * buscarLibro() opens an EntityManager but never calls em.close().
         * This is a resource-leak bug. The test documents it by verifying
         * that close() is NOT called (i.e. the bug exists).
         */
        @Test
        @DisplayName("BUG: buscarLibro never closes the EntityManager — resource leak")
        void buscarLibro_doesNotCloseEm_bug() {
            when(em.find(Libro.class, 1L)).thenReturn(new Libro("L", "0", 1.0, null));

            service.buscarLibro(1L);

            verify(em, never()).close();  // documents the bug — close() is missing
        }
    }

    // ======================================================================
    //  addLibro — transaction state on exception
    // ======================================================================

    @Nested
    @DisplayName("Service.addLibro — transaction state on failure")
    class AddLibroTransactionTest {

        @Test
        @DisplayName("When UnsupportedOperationException is thrown, tx.commit() is never called")
        void addLibro_exceptionPreventsCommit() {
            Editorial ed = new Editorial("Ed", "País"); // unmodifiable List.of()
            ed.setId(1L);
            when(em.find(Editorial.class, 1L)).thenReturn(ed);

            assertThrows(UnsupportedOperationException.class,
                    () -> service.addLibro(1L, new Libro("L", "0", 5.0, ed)));

            verify(tx).begin();
            verify(tx, never()).commit();  // transaction is never committed on exception
        }
    }

    // ======================================================================
    //  listarAutoresLibro — edge cases
    // ======================================================================

    @Nested
    @DisplayName("Service.listarAutoresLibro — edge cases")
    class ListarAutoresLibroEdgeCasesTest {

        @Test
        @DisplayName("Works with empty autores list — does not throw")
        void emptyAutoresList_doesNotThrow() {
            Libro libro = spy(new Libro("L", "0", 5.0, null));
            doReturn(new ArrayList<>()).when(libro).getAutores();
            when(em.find(Libro.class, 1L)).thenReturn(libro);

            assertDoesNotThrow(() -> service.listarAutoresLibro(1L));
            verify(em).close();
        }

        @Test
        @DisplayName("Works with multiple autores")
        void multipleAutores() {
            Autor a1 = new Autor(); a1.setNombre("Uno");
            Autor a2 = new Autor(); a2.setNombre("Dos");
            Libro libro = spy(new Libro("L", "0", 5.0, null));
            doReturn(List.of(a1, a2)).when(libro).getAutores();
            when(em.find(Libro.class, 2L)).thenReturn(libro);

            assertDoesNotThrow(() -> service.listarAutoresLibro(2L));
            verify(libro).getAutores();
        }
    }

    // ======================================================================
    //  listarLibrosAutor — edge cases
    // ======================================================================

    @Nested
    @DisplayName("Service.listarLibrosAutor — edge cases")
    class ListarLibrosAutorEdgeCasesTest {

        @Test
        @DisplayName("Works with empty libros list — does not throw")
        void emptyLibrosList_doesNotThrow() {
            Autor autor = spy(new Autor());
            doReturn(new ArrayList<>()).when(autor).getLibros();
            when(em.find(Autor.class, 1L)).thenReturn(autor);

            assertDoesNotThrow(() -> service.listarLibrosAutor(1L));
            verify(em).close();
        }

        @Test
        @DisplayName("Works with multiple libros")
        void multipleLibros() {
            Libro l1 = new Libro("L1", "1", 1.0, null);
            Libro l2 = new Libro("L2", "2", 2.0, null);
            Autor autor = spy(new Autor());
            doReturn(List.of(l1, l2)).when(autor).getLibros();
            when(em.find(Autor.class, 3L)).thenReturn(autor);

            assertDoesNotThrow(() -> service.listarLibrosAutor(3L));
            verify(autor).getLibros();
        }
    }

    // ======================================================================
    //  addAutorALibro — accumulation behaviour
    // ======================================================================

    @Nested
    @DisplayName("Service.addAutorALibro — accumulation")
    class AddAutorALibroAccumulationTest {

        @Test
        @DisplayName("Adding two authors sequentially results in both being present")
        void addingTwoAuthors_bothPresent() {
            Autor a1 = new Autor(); a1.setId(1L);
            Autor a2 = new Autor(); a2.setId(2L);

            Libro libro = new Libro("L", "0", 5.0, null);
            libro.setId(10L);
            List<Autor> autores = new ArrayList<>();
            libro.setAutores(autores);

            when(em.find(Libro.class, 10L)).thenReturn(libro);
            when(em.find(Autor.class, 1L)).thenReturn(a1);
            when(em.find(Autor.class, 2L)).thenReturn(a2);
            when(em.merge(libro)).thenReturn(libro);

            service.addAutorALibro(1L, 10L);
            service.addAutorALibro(2L, 10L);

            assertEquals(2, libro.getAutores().size());
            assertTrue(libro.getAutores().contains(a1));
            assertTrue(libro.getAutores().contains(a2));
        }
    }

    // ======================================================================
    //  addLibroConAutores — editorial is set on libro before persist
    // ======================================================================

    @Nested
    @DisplayName("Service.addLibroConAutores — libro editorial assignment")
    class AddLibroConAutoresEditorialTest {

        @Test
        @DisplayName("Libro's editorial is set to the found editorial before persist")
        void libroEditorialIsSetBeforePersist() {
            Editorial ed = new Editorial("Ed", "País");
            ed.setId(1L);
            when(em.find(Editorial.class, 1L)).thenReturn(ed);
            doNothing().when(service).addAutorALibro(anyLong(), anyLong());

            Libro libro = new Libro("L", "0", 5.0, null);
            assertNull(libro.getEditorial()); // starts without editorial

            service.addLibroConAutores(1L, libro, List.of());

            // After the call the editorial must have been assigned
            assertSame(ed, libro.getEditorial());
        }
    }
}