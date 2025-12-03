package com.auza.view;

import com.auza.service.JogoRMI;
import com.auza.model.Board; 

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.ActionEvent;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.HashSet;
import java.util.Set;
import javax.swing.Timer; 

public class TelaJogo extends JFrame {

    private JPanel painelJogador;
    private JPanel painelInimigo;
    private JTextArea areaMensagens;
    private JButton btnIniciar;
    private JButton btnReiniciar;
    private JLabel statusTurnoLabel;
    
    private JogoRMI jogo;
    private String playerName = "Jogador1"; 
    
    private Set<String> inimigoAtirado = new HashSet<>(); 
    private boolean partidaFinalizada = false;
    private Timer pollingTimer; 

    public TelaJogo() {
        setTitle("Batalha Naval RMI");
        setSize(900, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        getContentPane().setBackground(new Color(15, 23, 42));

        JPanel topPanel = new JPanel(new BorderLayout(10, 10));
        topPanel.setOpaque(false);
        
        JTextField playerNameField = new JTextField(playerName, 10);
        playerNameField.setHorizontalAlignment(SwingConstants.CENTER);
        playerNameField.setEditable(true);
        playerNameField.setFont(new Font("Consolas", Font.BOLD, 16));

        statusTurnoLabel = new JLabel("AGUARDANDO CONEXÃO...", SwingConstants.CENTER);
        statusTurnoLabel.setFont(new Font("Consolas", Font.BOLD, 18));
        statusTurnoLabel.setForeground(Color.WHITE);
        statusTurnoLabel.setOpaque(true);
        statusTurnoLabel.setBackground(new Color(75, 85, 99));
        
        btnIniciar = new JButton("Registrar / Iniciar");
        btnReiniciar = new JButton("Reiniciar");
        btnReiniciar.setEnabled(false);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        btnPanel.setOpaque(false);
        btnPanel.add(btnIniciar);
        btnPanel.add(btnReiniciar);

        topPanel.add(playerNameField, BorderLayout.WEST);
        topPanel.add(statusTurnoLabel, BorderLayout.CENTER);
        topPanel.add(btnPanel, BorderLayout.EAST);

        painelJogador = criarGrade("Seu Tabuleiro (Navios Visíveis)", true);
        painelInimigo = criarGrade("Tabuleiro Inimigo (Alvo)", false);

        JPanel boardsPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        boardsPanel.setOpaque(false);
        boardsPanel.add(painelJogador);
        boardsPanel.add(painelInimigo);

        areaMensagens = new JTextArea(7, 30);
        areaMensagens.setEditable(false);
        areaMensagens.setBackground(new Color(241, 245, 249));
        areaMensagens.setFont(new Font("Consolas", Font.PLAIN, 14));
        JScrollPane scrollPane = new JScrollPane(areaMensagens);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Log de Eventos"));
        
        add(topPanel, BorderLayout.NORTH);
        add(boardsPanel, BorderLayout.CENTER);
        add(scrollPane, BorderLayout.SOUTH);
        
        configurarListeners(playerNameField);
    }
    
    private JPanel criarGrade(String titulo, boolean isPlayerBoard) {
        JPanel panel = new JPanel(new GridLayout(10, 10));
        panel.setBorder(BorderFactory.createTitledBorder(titulo));
        panel.setPreferredSize(new Dimension(400, 400));
        
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                JButton btn = new JButton();
                btn.setBackground(new Color(203, 213, 225));
                btn.setActionCommand(i + "," + j); 
                btn.setEnabled(!isPlayerBoard); 
                if (!isPlayerBoard) {
                    btn.addActionListener(e -> tentarJogada(e, btn));
                }
                panel.add(btn);
            }
        }
        return panel;
    }

    private void configurarListeners(JTextField playerNameField) {
        
        btnIniciar.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                playerName = playerNameField.getText().trim();
                if (playerName.isEmpty()) {
                    JOptionPane.showMessageDialog(TelaJogo.this, "Por favor, insira um nome de jogador.", "Erro", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                
                try {
                    Registry registry = LocateRegistry.getRegistry("localhost", 1099);
                    jogo = (JogoRMI) registry.lookup("JogoBatalha");
                    
                    String resp = jogo.registrarJogador(playerName);
                    areaMensagens.append("Servidor: " + resp + "\n");
                    
                    if (resp.startsWith("OK:")) {
                        btnIniciar.setEnabled(false);
                        btnReiniciar.setEnabled(true);
                        partidaFinalizada = false;
                        
                        iniciarPolling();
                    }

                } catch (Exception ex) {
                    areaMensagens.append("Erro de conexão/registro RMI: " + ex.getMessage() + "\n");
                    ex.printStackTrace();
                }
            }
        });

        btnReiniciar.addActionListener(e -> {
            try {
                if (pollingTimer != null) pollingTimer.stop();
                
                String resp = jogo.reiniciarPartida(playerName); 
                
                areaMensagens.append("Reiniciando partida...\n");
                inimigoAtirado.clear();
                resetButtons();
                
                // Trata a resposta de registro
                if (resp.startsWith("OK:")) {
                    partidaFinalizada = false;
                    btnIniciar.setEnabled(false);
                    btnReiniciar.setEnabled(true);
                    iniciarPolling(); // Reinicia o polling
                } else {
                     areaMensagens.append("Erro ao reiniciar: " + resp + "\n");
                }
                
            } catch (Exception ex) {
                areaMensagens.append("Erro ao reiniciar partida: " + ex.getMessage() + "\n");
                ex.printStackTrace();
            }
        });
    }
    
    private void iniciarPolling() {
        if (pollingTimer != null) {
            pollingTimer.stop();
        }
        
        pollingTimer = new Timer(500, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (partidaFinalizada) {
                    pollingTimer.stop();
                    return;
                }
                
                try {
                    String status = jogo.obterStatusPartida(playerName);
                    processarStatusPartida(status);

                } catch (Exception ex) {
                    areaMensagens.append("Erro na comunicação RMI (Polling): Servidor inativo?\n");
                    pollingTimer.stop();
                    disableAllButtons();
                }
            }
        });
        pollingTimer.setInitialDelay(1000); 
        pollingTimer.start();
    }

    private void atualizarIndicadorTurno(String status) {
        switch (status) {
            case "SUA_VEZ":
                statusTurnoLabel.setText(">>> SUA VEZ DE ATIRAR <<<");
                statusTurnoLabel.setBackground(new Color(22, 163, 74)); // Verde
                statusTurnoLabel.setForeground(Color.WHITE);
                if (!partidaFinalizada) enableAllButtons(); 
                break;
            case "VEZ_DO_ADVERSARIO":
                statusTurnoLabel.setText("AGUARDANDO JOGADA DO ADVERSÁRIO...");
                statusTurnoLabel.setBackground(new Color(234, 179, 8)); // Amarelo
                statusTurnoLabel.setForeground(Color.BLACK);
                disableAllButtons();
                break;
            case "ESPERANDO_P2":
                statusTurnoLabel.setText("AGUARDANDO SEGUNDO JOGADOR...");
                statusTurnoLabel.setBackground(new Color(239, 68, 68)); // Vermelho
                statusTurnoLabel.setForeground(Color.WHITE);
                disableAllButtons();
                break;
            default:
                statusTurnoLabel.setText("STATUS DESCONHECIDO");
                statusTurnoLabel.setBackground(Color.GRAY);
                statusTurnoLabel.setForeground(Color.WHITE);
                disableAllButtons();
                break;
        }
    }

    private void processarStatusPartida(String status) {
        if (status.startsWith("FINALIZADA:")) {
            if (!partidaFinalizada) {
                String vencedor = status.substring("FINALIZADA:".length());
                areaMensagens.append("--- PARTIDA FINALIZADA ---\n");
                if (vencedor.equals(playerName)) {
                    areaMensagens.append(" VOCÊ VENCEU O JOGO! \n");
                } else {
                    areaMensagens.append(" Você perdeu. O vencedor foi: " + vencedor + "\n");
                }
                statusTurnoLabel.setText("FIM DE JOGO!");
                statusTurnoLabel.setBackground(new Color(107, 33, 168)); partidaFinalizada = true;
                disableAllButtons();
                if (pollingTimer != null) pollingTimer.stop();
            }
        } else {
            atualizarIndicadorTurno(status);
        }
    }

    private void tentarJogada(ActionEvent e, JButton botao) {
        if (partidaFinalizada) return;
        
        String command = botao.getActionCommand();
        if (inimigoAtirado.contains(command)) {
            areaMensagens.append("Você já atirou nesta coordenada.\n");
            return;
        }

        String[] parts = command.split(",");
        int x = Integer.parseInt(parts[0]);
        int y = Integer.parseInt(parts[1]);

        try {
            disableAllButtons(); 
            
            String resp = jogo.realizarJogada(x, y, playerName);
            processarRespostaJogada(resp, botao);

            if (resp.equals("AGUA")) {
                statusTurnoLabel.setText("ÁGUA! Vez do Adversário.");
            } else if (resp.startsWith("FOGO") || resp.startsWith("AFUNDOU")) {
                statusTurnoLabel.setText("FOGO! Jogue novamente.");
                enableAllButtons(); 
            }
            
        } catch (Exception ex) {
            areaMensagens.append("Erro ao realizar jogada: " + ex.getMessage() + "\n");
            ex.printStackTrace();
            enableAllButtons();
        }
    }

    private void processarRespostaJogada(String resp, JButton botao) {
        
        inimigoAtirado.add(botao.getActionCommand());
        
        if (resp.equals("AGUA")) {
            botao.setBackground(new Color(96, 165, 250));
            botao.setText("~");
            botao.setEnabled(false);
            areaMensagens.append("Resultado: ÁGUA. Vez do Adversário.\n");
            return;
        }
        
        if (resp.equals("FOGO")) {
            botao.setBackground(new Color(249, 115, 22)); 
            botao.setText("H");
            botao.setEnabled(false);
            areaMensagens.append("Resultado: FOGO! Jogue novamente.\n");
            return;
        }
        
        if (resp.startsWith("AFUNDOU:")) {
            String[] parts = resp.split(";");
            String sunkPart = parts[0];
            String shipName = sunkPart.substring(sunkPart.indexOf(":")+1);
            
            botao.setBackground(new Color(185, 28, 28)); 
            botao.setText("X");
            botao.setEnabled(false);
            areaMensagens.append("Resultado: AFUNDOU o navio: " + shipName + "\n");
            
            if (resp.contains("RESULT:VENCEU")) {
                partidaFinalizada = true;
                areaMensagens.append("VOCÊ VENCEU! Todos os navios inimigos foram destruídos. \n");
                disableAllButtons();
                if (pollingTimer != null) pollingTimer.stop();
            }
            return;
        }
        
        if (resp.startsWith("JA_ATIRADO")) {
            areaMensagens.append("Atenção: Você já atirou neste local. Tente novamente.\n");
            return;
        }

        if (resp.startsWith("ERROR:")) {
            areaMensagens.append("Erro do servidor: " + resp + "\n");
            return;
        }
        areaMensagens.append("Resposta desconhecida: " + resp + "\n");
    }

    private void resetButtons() {
        Component[] comps = painelInimigo.getComponents();
        for (Component c : comps) {
            if (c instanceof JButton) {
                JButton b = (JButton)c;
                b.setEnabled(true);
                b.setText(""); 
                b.setBackground(new Color(203,213,225));
            }
        }
        
        statusTurnoLabel.setText("AGUARDANDO...");
        statusTurnoLabel.setBackground(new Color(75, 85, 99));
    }

    private void disableAllButtons() {
        Component[] comps = painelInimigo.getComponents();
        for (Component c : comps) {
            if (c instanceof JButton) {
                JButton b = (JButton)c;
                b.setEnabled(false);
            }
        }
    }

    private void enableAllButtons() {
        Component[] comps = painelInimigo.getComponents();
        for (Component c : comps) {
            if (c instanceof JButton) {
                JButton b = (JButton)c;
                if (!inimigoAtirado.contains(b.getActionCommand())) {
                    b.setEnabled(true);
                }
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new TelaJogo().setVisible(true);
        });
    }
}