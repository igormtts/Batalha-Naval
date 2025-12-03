package com.auza.service;

import com.auza.model.*;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import com.auza.dao.PartidaDAO;
import com.auza.model.persistence.Partida;

public class JogoRMIImpl extends UnicastRemoteObject implements JogoRMI {

    private static final int BOARD_SIZE = 10;
    private static final List<ShipSpec> FLEET = Arrays.asList(
            new ShipSpec("Porta-aviões", 5),
            new ShipSpec("Encouraçado", 4),
            new ShipSpec("Submarino", 3),
            new ShipSpec("Cruzador", 3),
            new ShipSpec("Destroier", 2)
    );

    // Map para armazenar as sessões. A chave é o nome do Jogador 1 (ID da sessão).
    private final Map<String, GameSession> sessions = new HashMap<>();
    private final Random rnd = new Random();
    
    // Novo campo: Inicializa o Data Access Object para persistência
    private final PartidaDAO partidaDAO = new PartidaDAO(); 
    
    // Construtor obrigatório do RMI
    protected JogoRMIImpl() throws RemoteException {
        super();
    }

    @Override
    public synchronized String registrarJogador(String nome) throws RemoteException {
        // 1. Tenta encontrar uma sessão aberta (com P1, mas sem P2)
        Optional<GameSession> openSessionOpt = sessions.values().stream()
                .filter(s -> s.player2Name == null && !s.player1Name.equals(nome))
                .findFirst();

        if (openSessionOpt.isPresent()) {
            // --- JOGADOR 2 CONECTA ---
            GameSession session = openSessionOpt.get();
            session.player2Name = nome;
            session.boardP2 = createBoardWithFleet();
            session.isReady = true;
            session.currentTurn = session.player1Name; // P1 começa
            
            // Requer que você tenha adicionado o método setPublic em Board.java
            session.boardP1.setPublic(true); 

            return "OK:Conectado a sessão de " + session.player1Name + ". Você é o Jogador 2. Seu adversário joga primeiro.";

        } else if (!sessions.containsKey(nome)) {
            // --- JOGADOR 1 CONECTA (Cria nova sessão) ---
            GameSession session = new GameSession(nome, createBoardWithFleet());
            sessions.put(nome, session);

            return "OK:Sessão criada. Você é o Jogador 1. Esperando um segundo jogador...";
        } else {
            // Jogador já está registrado.
            return "ERROR:Você já criou uma sessão ou já está conectado. Aguarde o outro jogador.";
        }
    }

    // Método auxiliar para localizar a GameSession
    private GameSession findSession(String playerName) {
        return sessions.values().stream()
                .filter(s -> playerName.equals(s.player1Name) || playerName.equals(s.player2Name))
                .findFirst()
                .orElse(null);
    }
    
    // MÉTODO USADO PELO CLIENTE PARA POLLING (Verifica Status/Turno)
    @Override
    public synchronized String obterStatusPartida(String jogador) throws RemoteException {
        GameSession session = findSession(jogador);
        if (session == null) return "ERROR:Jogador não registrado.";

        if (!session.isReady) return "ESPERANDO_P2";

        if (session.gameOver) {
            // Determina quem afundou o tabuleiro do outro.
            String vencedor = session.boardP1.allSunk() ? session.player2Name : session.player1Name;
            return "FINALIZADA:" + vencedor;
        }

        if (jogador.equals(session.currentTurn)) {
            return "SUA_VEZ";
        } else {
            return "VEZ_DO_ADVERSARIO";
        }
    }
    
    // --- MÉTODO CORRIGIDO (resolve o erro de compilação) ---
    // Este método é exigido pela interface JogoRMI.
    @Override
    public synchronized String verificarTurnoEStatus(String jogador) throws RemoteException {
        return obterStatusPartida(jogador);
    }


    @Override
    public synchronized String realizarJogada(int x, int y, String jogador) throws RemoteException {
        GameSession session = findSession(jogador);
        if (session == null) return "ERROR:Jogador não registrado.";
        if (!session.isReady) return "ERROR:Aguardando o segundo jogador.";
        if (session.gameOver) return "ERROR:Partida finalizada.";
        
        // 1. Verifica o turno
        if (!jogador.equals(session.currentTurn)) {
            return "ERROR:Não é sua vez.";
        }

        Coordinate c = new Coordinate(x, y);

        // 2. Identifica o adversário e seu tabuleiro
        String adversario;
        Board tabuleiroAdversario;
        
        if (jogador.equals(session.player1Name)) {
            adversario = session.player2Name;
            tabuleiroAdversario = session.boardP2;
        } else { // Jogador é o player2Name
            adversario = session.player1Name;
            tabuleiroAdversario = session.boardP1;
        }

        // 3. Realiza o disparo
        if (tabuleiroAdversario.alreadyShot(c)) {
            return "JA_ATIRADO";
        }
        tabuleiroAdversario.addShot(c);
        
        Optional<Ship> shipOpt = tabuleiroAdversario.shipAt(c);
        
        if (!shipOpt.isPresent()) {
            // ÁGUA: Passa o turno
            session.currentTurn = adversario;
            return "AGUA";
            
        } else {
            // FOGO/AFUNDOU
            Ship s = shipOpt.get();
            s.registerHit(c);
            
            if (s.isSunk()) {
                // Navio afundado
                if (tabuleiroAdversario.allSunk()) {
                    // Partida finalizada: Jogador VENCEU
                    session.gameOver = true;
                    
                    // --- AÇÃO DE PERSISTÊNCIA: SALVAR NO BANCO ---
                    String vencedor = jogador;
                    String perdedor = adversario;
                    
                    Partida partida = new Partida(vencedor, perdedor);
                    
                    if (partidaDAO.salvarPartida(partida)) {
                        System.out.println("✅ Partida salva no banco: " + vencedor + " venceu " + perdedor + ".");
                    } else {
                        System.err.println("❌ Falha crítica ao salvar a partida no banco de dados!");
                    }
                    // ------------------------------------------

                    return "AFUNDOU:" + s.getName() + ";RESULT:VENCEU";
                } else {
                    // Apenas afundou, mas pode jogar de novo (FOGO)
                    return "AFUNDOU:" + s.getName();
                }
            } else {
                // Apenas FOGO, joga de novo
                return "FOGO";
            }
        }
    }

    @Override
    public synchronized String reiniciarPartida(String jogador) throws RemoteException {
        GameSession session = findSession(jogador);
        if (session != null) {
            // Remove a sessão. Ambos os jogadores precisarão se reconectar.
            sessions.remove(session.player1Name);
        }
        // Retorna o registro para que o cliente se registre novamente imediatamente
        return registrarJogador(jogador);
    }
    
    // --- Métodos Auxiliares e Classes Internas ---

    private Board createBoardWithFleet() {
        Board b = new Board(BOARD_SIZE);
        for (ShipSpec spec : FLEET) {
            Ship ship = new Ship(spec.name, spec.size);
            boolean ok = b.placeShipRandomly(ship, rnd);
            if (!ok) {
                // Tenta novamente em caso de falha de colocação
                b = new Board(BOARD_SIZE);
                for (ShipSpec s2 : FLEET) {
                    Ship sh = new Ship(s2.name, s2.size);
                    b.placeShipRandomly(sh, rnd);
                }
                return b;
            }
        }
        return b;
    }

    private static class ShipSpec {
        String name; int size;
        ShipSpec(String n, int s) { name = n; size = s; }
    }
    
    // ESTADO DA SESSÃO
    private static class GameSession {
        String sessionId; 
        
        String player1Name;
        String player2Name;
        
        Board boardP1;
        Board boardP2; 
        
        String currentTurn;
        
        boolean isReady = false; 
        boolean gameOver = false;
        
        public GameSession(String p1Name, Board b1) {
            this.sessionId = p1Name;
            this.player1Name = p1Name;
            this.boardP1 = b1;
        }
    }
}