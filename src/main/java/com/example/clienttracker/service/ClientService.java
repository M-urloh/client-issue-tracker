package com.example.clienttracker.service;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.exception.ObjectNotFoundException;
import com.example.clienttracker.model.Client;
import com.example.clienttracker.repository.ClientRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClientService {

    private final ClientRepository clientRepository;

    public ClientService(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    @Transactional
    public Client addClient(String name) {
        String cleanName = validateName(name);

        if (clientRepository.existsByNameIgnoreCase(cleanName)) {
            throw new InvalidFieldException("name",
                    "A client with this name already exists.");
        }

        return clientRepository.save(new Client(cleanName));
    }

    @Transactional
    public void renameClient(long id, String name) {
        Client client = findById(id);
        String cleanName = validateName(name);

        if (clientRepository.existsByNameIgnoreCaseAndIdNot(cleanName, id)) {
            throw new InvalidFieldException("name",
                    "A client with this name already exists.");
        }

        client.setName(cleanName);
        clientRepository.save(client);
    }

    private String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidFieldException("name", "Enter a client name.");
        }

        return name.strip();
    }

    public List<Client> getClients() {
        return clientRepository.findAll(Sort.by("id"));
    }

    public Client findById(long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new ObjectNotFoundException("Client", id));
    }
}
