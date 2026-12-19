package pe.preu.javaapp;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Prohibir las escrituras administrativas no migradas. No simular éxito. */
@RestController
public class UnportedGuard {
  @RequestMapping(path="/api/{*unported}",method={RequestMethod.POST,RequestMethod.PUT,RequestMethod.PATCH,RequestMethod.DELETE})
  public void disabledWrites() {
    throw new ApiProblem(HttpStatus.NOT_IMPLEMENTED,"Esta operación todavía no se ha migrado a Java. No se han modificado datos.");
  }
}
