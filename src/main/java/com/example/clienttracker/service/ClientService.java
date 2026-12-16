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
    private static final String DUPLICATE = "A client with this name already exists.";

    private final ClientRepository clientRepository;

    public ClientService(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    @Transactional
    public Client addClient(String name) {
        String cleanName = NameValidation.required(name, "client");

        if (clientRepository.existsByNameIgnoreCase(cleanName)) {
            throw new InvalidFieldException("name", DUPLICATE);
        }

        return NameValidation.saveUnique(clientRepository, new Client(cleanName), DUPLICATE);
    }

    @Transactional
    public void renameClient(long id, String name) {
        Client client = findById(id);
        String cleanName = NameValidation.required(name, "client");

        if (clientRepository.existsByNameIgnoreCaseAndIdNot(cleanName, id)) {
            throw new InvalidFieldException("name", DUPLICATE);
        }

        client.setName(cleanName);
        NameValidation.saveUnique(clientRepository, client, DUPLICATE);
    }

    public List<Client> getClients() {
        return clientRepository.findAll(Sort.by("id"));
    }

    public Client findById(long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new ObjectNotFoundException("Client", id));
    }
}
