package pe.preu.javaapp;

import org.springframework.http.HttpStatus;

public final class ApiProblem extends RuntimeException {
    public final HttpStatus status;
    public ApiProblem(HttpStatus status, String message) {super(message);this.status=status;}
}
