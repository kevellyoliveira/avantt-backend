
package com.avantt_backend.service;

import com.avantt_backend.dto.UsuarioRequestDTO;
import com.avantt_backend.dto.UsuarioResponseDTO;
import com.avantt_backend.entity.Perfil;
import com.avantt_backend.entity.Usuario;
import com.avantt_backend.exception.ConflictException;
import com.avantt_backend.exception.ResourceNotFoundException;
import com.avantt_backend.repository.ExistenceRepository;
import com.avantt_backend.repository.PerfilRepository;
import com.avantt_backend.repository.UsuarioRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final Integer ORGANIZACAO_ID = 1;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ExistenceRepository existenceRepository;

    @Mock
    private PerfilRepository perfilRepository;

    @Mock
    private AuthService authService;

    @Mock
    private EntityManager em;

    @InjectMocks
    private UsuarioService usuarioService;

    @BeforeEach
    void injectEntityManager() throws Exception {
        Field field = UsuarioService.class.getDeclaredField("em");
        field.setAccessible(true);
        field.set(usuarioService, em);
    }

    private UsuarioRequestDTO buildRequest(
            String name, String email, Integer perfilId) {

        UsuarioRequestDTO dto = new UsuarioRequestDTO();
        dto.setName(name);
        dto.setEmail(email);
        dto.setPerfilId(perfilId);
        dto.setRole("Colaborador");
        dto.setPapel("developer");

        return dto;
    }

    @Test
    void create_withDuplicateEmail_throwsConflict() {

        UsuarioRequestDTO dto =
                buildRequest("Ana", "ana@example.com", 1);

        when(usuarioRepository.existsByEmail(dto.getEmail()))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> usuarioService.create(dto, ORGANIZACAO_ID)
        );

        verify(usuarioRepository).existsByEmail(dto.getEmail());
        verifyNoInteractions(existenceRepository);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void create_withValidData_savesAndReturnsDto() {

        UsuarioRequestDTO dto =
                buildRequest("Bruno Lima", "bruno@example.com", 2);
        dto.setPapel(null);

        when(usuarioRepository.existsByEmail(dto.getEmail()))
                .thenReturn(false);

        when(existenceRepository.existsPerfilById(dto.getPerfilId()))
                .thenReturn(true);

        Perfil perfil = new Perfil();
        perfil.setId(dto.getPerfilId());
        perfil.setNome("Desenvolvedor");
        when(perfilRepository.findById(dto.getPerfilId()))
                .thenReturn(Optional.of(perfil));

        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(invocation -> {
                    Usuario usuario = invocation.getArgument(0);

                    usuario.setId(1);

                    return usuario;
                });

        UsuarioResponseDTO res =
                usuarioService.create(dto, ORGANIZACAO_ID);

        assertNotNull(res);
        assertEquals("1", res.getId());
        assertEquals("Bruno Lima", res.getName());
        assertEquals("bruno@example.com", res.getEmail());
        assertEquals("developer", res.getPapel());
        assertEquals("BL", res.getAvatar());
        assertEquals("#2563eb", res.getColor());
        assertNotNull(res.getProjects());
        assertNotNull(res.getTasks());

        verify(usuarioRepository).existsByEmail(dto.getEmail());
        verify(existenceRepository).existsPerfilById(dto.getPerfilId());
        verify(perfilRepository).findById(dto.getPerfilId());

        verify(usuarioRepository).save(argThat(usuario ->
                ORGANIZACAO_ID.equals(usuario.getOrganizacaoId())
                        && "Bruno Lima".equals(usuario.getNome())
                        && "bruno@example.com".equals(usuario.getEmail())
                        && "developer".equals(usuario.getPapel())
        ));

        verify(em).flush();
        verify(em).refresh(any(Usuario.class));
        verify(authService).iniciarPrimeiroAcesso(1);
    }

    @Test
    void create_withMissingPerfil_throwsNotFound() {

        UsuarioRequestDTO dto =
                buildRequest("Carlos", "carlos@example.com", 99);

        when(usuarioRepository.existsByEmail(dto.getEmail()))
                .thenReturn(false);

        when(existenceRepository.existsPerfilById(dto.getPerfilId()))
                .thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.create(dto, ORGANIZACAO_ID)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());

        verify(usuarioRepository).existsByEmail(dto.getEmail());
        verify(existenceRepository).existsPerfilById(dto.getPerfilId());
        verifyNoInteractions(perfilRepository);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void create_withoutOrganization_throwsBadRequest() {

        UsuarioRequestDTO dto =
                buildRequest("Carlos", "carlos@example.com", 2);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.create(dto, null)
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(existenceRepository);
    }

    @Test
    void update_existingUser_updatesAndReturnsDto() {

        Usuario existing = new Usuario();
        existing.setId(5);
        existing.setNome("Marcia");
        existing.setEmail("marcia@old.com");
        existing.setCargo("Dev");

        when(usuarioRepository.findById(5))
                .thenReturn(Optional.of(existing));

        when(usuarioRepository.save(existing))
                .thenReturn(existing);

        UsuarioRequestDTO dto = new UsuarioRequestDTO();
        dto.setName("Marcia Silva");
        dto.setAvatar(null);
        dto.setColor(null);

        UsuarioResponseDTO res = usuarioService.update(5, dto);

        assertNotNull(res);
        assertEquals("5", res.getId());
        assertEquals("Marcia Silva", res.getName());
        assertEquals("MS", res.getAvatar());
        assertEquals("#2563eb", res.getColor());

        verify(usuarioRepository).findById(5);
        verify(usuarioRepository).save(existing);
    }

    @Test
    void update_nonExistingUser_throwsNotFound() {

        when(usuarioRepository.findById(99))
                .thenReturn(Optional.empty());

        UsuarioRequestDTO dto = new UsuarioRequestDTO();

        assertThrows(
                ResourceNotFoundException.class,
                () -> usuarioService.update(99, dto)
        );

        verify(usuarioRepository).findById(99);
    }

    @Test
    void update_changeEmailToExisting_throwsConflict() {

        Usuario existing = new Usuario();
        existing.setId(7);
        existing.setNome("Pedro");
        existing.setEmail("pedro@old.com");

        when(usuarioRepository.findById(7))
                .thenReturn(Optional.of(existing));

        UsuarioRequestDTO dto = new UsuarioRequestDTO();
        dto.setEmail("taken@example.com");

        when(usuarioRepository.existsByEmail(dto.getEmail()))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> usuarioService.update(7, dto)
        );

        verify(usuarioRepository).findById(7);
        verify(usuarioRepository).existsByEmail(dto.getEmail());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void update_success_changesFields() {

        Usuario existing = new Usuario();
        existing.setId(2);
        existing.setNome("Old Name");
        existing.setEmail("old@example.com");

        when(usuarioRepository.findById(2))
                .thenReturn(Optional.of(existing));

        when(usuarioRepository.existsByEmail("new@example.com"))
                .thenReturn(false);

        when(usuarioRepository.save(existing))
                .thenReturn(existing);

        UsuarioRequestDTO dto = new UsuarioRequestDTO();
        dto.setName("New Name");
        dto.setEmail("new@example.com");

        UsuarioResponseDTO res = usuarioService.update(2, dto);

        assertEquals("2", res.getId());
        assertEquals("New Name", res.getName());
        assertEquals("new@example.com", res.getEmail());

        verify(usuarioRepository).findById(2);
        verify(usuarioRepository).existsByEmail("new@example.com");
        verify(usuarioRepository).save(existing);
    }

    @Test
    void listForOrganization_limitsUsersAndProjectNamesToAccessibleData() {
        Query query = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(query);
        when(query.setParameter("organizacaoId", ORGANIZACAO_ID)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(
                new Object[]{10, "Ana", "ana@example.com", "Dev", "developer", 11, "Projeto visivel"},
                new Object[]{10, "Ana", "ana@example.com", "Dev", "developer", 12, "Projeto indisponivel"}
        ));

        List<UsuarioResponseDTO> result =
                usuarioService.listForOrganization(
                        ORGANIZACAO_ID,
                        null,
                        List.of(11)
                );

        assertEquals(1, result.size());
        assertEquals(ORGANIZACAO_ID, result.get(0).getOrganizacaoId());
        assertEquals("developer", result.get(0).getPapel());
        assertEquals(List.of("Projeto visivel"), result.get(0).getProjects());
        verify(em).createNativeQuery(argThat(sql ->
                sql.contains("u.organizacao_id = :organizacaoId")
                        && sql.contains("JOIN projeto_usuario pu")
        ));
    }

    @Test
    void listForOrganization_withInaccessibleProjectReturnsEmptyWithoutQuery() {
        List<UsuarioResponseDTO> result =
                usuarioService.listForOrganization(
                        ORGANIZACAO_ID,
                        99,
                        List.of(11)
                );

        assertTrue(result.isEmpty());
        verifyNoInteractions(em);
    }
}
