package com.ideario.banco.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class TaxonomyEntitiesTest {

    @Test
    void lasFactoriasRechazanTextosVacios() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> UniversityEntity.crear(" ", "UNIMAG", 1L));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> UniversityEntity.crear("Universidad", null, 1L));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> FacultyEntity.crear(1L, "Facultad", " "));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> SubjectEntity.crear(1L, null, "ING-401"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> AcademicGroupEntity.crear(1L, "Grupo 1", "G1", " "));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TaxonomyImportEntity.registrar(1L, " ", "{}"));
    }

    @Test
    void lasFactoriasNormalizanConStrip() {
        UniversityEntity universidad = UniversityEntity.crear(
                "  Universidad del Magdalena  ", "  UNIMAGDALENA  ", 7L);

        assertThat(universidad.getName()).isEqualTo("Universidad del Magdalena");
        assertThat(universidad.getAcronym()).isEqualTo("UNIMAGDALENA");
        assertThat(universidad.getMunicipalityId()).isEqualTo(7L);

        AcademicGroupEntity grupo = AcademicGroupEntity.crear(3L, " Grupo 1 ", " G1 ", " 2026-1 ");
        assertThat(grupo.getCode()).isEqualTo("G1");
        assertThat(grupo.getTerm()).isEqualTo("2026-1");
    }

    @Test
    void todoNivelNaceActivoYSoloActivoAdmiteProyectosNuevos() {
        FacultyEntity facultad = FacultyEntity.crear(1L, "Facultad de Ingeniería", "ING");

        assertThat(facultad.isActive()).isTrue();
        assertThat(facultad.admiteProyectosNuevos()).isTrue();

        facultad.desactivar();
        assertThat(facultad.isActive()).isFalse();
        assertThat(facultad.admiteProyectosNuevos()).isFalse();

        facultad.activar();
        assertThat(facultad.admiteProyectosNuevos()).isTrue();
    }

    @Test
    void renombrarActualizaSinCambiarLaIdentidad() {
        SubjectEntity asignatura = SubjectEntity.crear(2L, "Proyecto de Grado", "ING-401");

        asignatura.renombrar("  Proyecto de Grado I  ");

        assertThat(asignatura.getName()).isEqualTo("Proyecto de Grado I");
        assertThat(asignatura.getCode()).isEqualTo("ING-401");
    }

    /** El resumen puede contener datos de la carga; no debe filtrarse por logs. */
    @Test
    void elRegistroDeImportacionNoExponeElResumenEnSuToString() {
        TaxonomyImportEntity importacion = TaxonomyImportEntity.registrar(
                9L, "2026-1", "{\"detalle\":\"contenido-sensible\"}");

        assertThat(importacion.toString())
                .doesNotContain("contenido-sensible")
                .contains("2026-1");
    }
}
