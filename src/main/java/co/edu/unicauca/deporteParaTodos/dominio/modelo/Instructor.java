package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Setter
@Getter
public class Instructor {
    private String inst_codigo;
    private Perfil perfil;
    private Integer eliminado;
    // Lineas deportivas que puede dictar. En una actualizacion, null = no tocarlas.
    private List<String> lineas;

}
