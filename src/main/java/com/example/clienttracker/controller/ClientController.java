package com.example.clienttracker.controller;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.form.NameForm;
import com.example.clienttracker.service.ClientService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class ClientController {
    private final ClientService clients;

    public ClientController(ClientService clients) {
        this.clients = clients;
    }

    @GetMapping("/clients")
    public String list(@ModelAttribute NameForm nameForm, Model model) {
        model.addAttribute("clients", clients.getClients());
        return "clients";
    }

    @PostMapping("/clients")
    public String add(@Valid @ModelAttribute NameForm form, BindingResult errors, Model model) {
        if (!errors.hasErrors()) {
            try {
                clients.addClient(form.name());
                return "redirect:/clients";
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return list(form, model);
    }

    @GetMapping("/clients/{id}/edit")
    public String edit(@PathVariable long id, Model model) {
        model.addAttribute("nameForm", new NameForm(clients.findById(id).getName()));
        return "edit-client";
    }

    @PostMapping("/clients/{id}/edit")
    public String rename(@PathVariable long id, @Valid @ModelAttribute NameForm form, BindingResult errors) {
        if (!errors.hasErrors()) {
            try {
                clients.renameClient(id, form.name());
                return "redirect:/clients";
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return "edit-client";
    }
}
