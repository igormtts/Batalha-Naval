package com.auza.model.persistence;

import javax.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
// Define o nome da tabela no banco
@Table(name = "partidas") 
public class Partida implements Serializable {

    // Chave primária
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Colunas da tabela
    @Column(name = "jogador_vencedor", nullable = false)
    private String vencedor;

    @Column(name = "jogador_perdedor", nullable = false)
    private String perdedor;
    
    // Opcional: Para armazenar a data e hora em que o registro foi criado
    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora; 
    
    // Construtor padrão exigido pelo JPA
    public Partida() {
        this.dataHora = LocalDateTime.now();
    }

    // Construtor para facilitar a criação do objeto no código do servidor
    public Partida(String vencedor, String perdedor) {
        this.vencedor = vencedor;
        this.perdedor = perdedor;
        this.dataHora = LocalDateTime.now();
    }

    // --- Getters e Setters ---
    
    public Long getId() {
        return id;
    }

    // Não precisa de setId, pois é gerado pelo banco.
    
    public String getVencedor() {
        return vencedor;
    }

    public void setVencedor(String vencedor) {
        this.vencedor = vencedor;
    }

    public String getPerdedor() {
        return perdedor;
    }

    public void setPerdedor(String perdedor) {
        this.perdedor = perdedor;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }
    
    // Não precisa de setDataHora pois é inicializado no construtor, mas pode ser útil se precisar alterar
    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }
}
