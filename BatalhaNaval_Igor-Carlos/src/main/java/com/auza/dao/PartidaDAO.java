package com.auza.dao;

import com.auza.model.persistence.Partida;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;

public class PartidaDAO {

    private static final EntityManagerFactory ENTITY_MANAGER_FACTORY = 
            Persistence.createEntityManagerFactory("batalha-naval-pu");

    
    public boolean salvarPartida(Partida partida) {
        EntityManager em = ENTITY_MANAGER_FACTORY.createEntityManager();
        
        try {
            em.getTransaction().begin();
            
            em.persist(partida);
            
            em.getTransaction().commit();
            
            return true;
        } catch (Exception e) {  if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            System.err.println(" Erro ao salvar partida no banco de dados:");
            e.printStackTrace();
            return false;
        } finally {
            em.close();
        }
    }
}
