package com.joedayz.training.expense;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

import java.util.List;

// TODO: Restringir el acceso al rol ADMIN
@Path( "/admin" )
public class AdminResource {

    @Inject
    ExpensesService expenses;

    @GET
    @Path( "/expenses" )
    public List<Expense> listAllExpenses() {
        return expenses.list();
    }

}