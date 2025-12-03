package com.auza.service;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class ServerMain {
    public static void main(String[] args) {
        try {
            Registry registry = LocateRegistry.createRegistry(1099);
            registry.rebind("JogoBatalha", new JogoRMIImpl());
            System.out.println(" Servidor RMI iniciado na porta 1099. Aguardando clientes...");
        } catch (Exception e) {
            System.err.println(" Erro ao iniciar o servidor RMI: " + e.toString());
            e.printStackTrace();
        }
    }
}
