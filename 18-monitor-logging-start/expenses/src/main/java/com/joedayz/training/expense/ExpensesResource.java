package com.joedayz.training.expense;

import java.util.List;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.NotFoundException;

@Path( "/expenses" )
public class ExpensesResource {

    @Inject
    ExpensesRepository expenses;

    @GET
    @Path( "/{name}" )
    public Expense getByName( @PathParam( "name" ) String name ) {
        try {
            return expenses.getByName( name );
        } catch( ExpenseNotFoundException e ) {
            throw new NotFoundException( e.getMessage() );
        }
    }

    @GET
    public List<Expense> getAll() {
        return expenses.list();
    }

}
