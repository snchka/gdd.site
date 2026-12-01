package gdd.exception;

import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import gdd.dto.ApiError;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError notFound(NotFoundException exception) {
        return new ApiError("NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError invalidTransition(InvalidStatusTransitionException exception) {
        return new ApiError("INVALID_STATUS_TRANSITION", exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError dataConflict() {
        return new ApiError("DATA_CONFLICT", "Такие данные уже есть. Проверьте введённые значения и попробуйте снова.");
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiError unauthorized() {
        return new ApiError("UNAUTHORIZED", "Проверьте логин и пароль и попробуйте снова");
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError forbidden() {
        return new ApiError("FORBIDDEN", "У вас нет прав для выполнения этого действия");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidBody(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> switch (error.getField()) {
                    case "comment" -> "Пожалуйста, укажите причину отклонения";
                    case "title" -> "Введите название документа длиной до 200 символов.";
                    case "username" -> "Введите имя пользователя длиной до 64 символов.";
                    case "email" -> "Проверьте адрес электронной почты.";
                    case "password" -> "Проверьте длину пароля.";
                    default -> "Проверьте заполненные поля и попробуйте снова.";
                })
                .findFirst()
                .orElse("Проверьте заполненные поля и попробуйте снова.");
        return new ApiError("INVALID_REQUEST", message);
    }

    @ExceptionHandler({
            ConstraintViolationException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidRequest() {
        return new ApiError("INVALID_REQUEST", "Проверьте введённые данные и попробуйте снова.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidInput(IllegalArgumentException exception) {
        return new ApiError("INVALID_REQUEST", exception.getMessage());
    }
}
