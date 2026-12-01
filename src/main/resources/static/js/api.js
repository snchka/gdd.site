const TOKEN_KEY = "gdd.jwt";
const connectionMessage = "Не удалось связаться с сервером. Попробуйте чуть позже";
const requestErrorCodes = new Set(["INVALID_REQUEST", "NOT_FOUND", "INVALID_STATUS_TRANSITION", "DATA_CONFLICT"]);

export function readToken() {
    return window.localStorage.getItem(TOKEN_KEY);
}

export function storeToken(token) {
    window.localStorage.setItem(TOKEN_KEY, token);
}

export function signOut(sessionExpired = false) {
    window.localStorage.removeItem(TOKEN_KEY);
    window.location.replace(sessionExpired ? "./login.html?session=expired" : "./login.html");
}

export function localizeValidation(form) {
    form.addEventListener("invalid", (event) => {
        const field = event.target;
        field.setCustomValidity(field.dataset.invalidMessage ?? "Проверьте это поле.");
    }, true);
    form.addEventListener("input", (event) => event.target.setCustomValidity(""));
}

class ApiError extends Error {
    constructor(status, message) {
        super(message);
        this.name = "ApiError";
        this.status = status;
    }
}

function preserveLargeIntegers(_key, value, context) {
    if (Number.isInteger(value) && !Number.isSafeInteger(value)) {
        // PostgreSQL BIGINT может превышать безопасный диапазон Number.
        if (!context?.source) {
            throw new Error("Невозможно прочитать целое число без потери точности.");
        }
        return context.source;
    }
    return value;
}

export async function request(path, { method = "GET", body, authenticated = true, expectJson = true } = {}) {
    const headers = new Headers({ Accept: "application/json" });

    if (authenticated) {
        const token = readToken();
        if (!token) {
            signOut();
            throw new ApiError(401, "Войдите в систему.");
        }
        headers.set("Authorization", `Bearer ${token}`);
    }

    if (body !== undefined) {
        headers.set("Content-Type", "application/json");
    }

    let response;
    try {
        response = await fetch(path, {
            method,
            headers,
            body: body === undefined ? undefined : JSON.stringify(body),
            cache: "no-store"
        });
    } catch {
        throw new ApiError(0, connectionMessage);
    }

    if (authenticated && response.status === 401) {
        signOut(true);
        throw new ApiError(401, "Сеанс завершился. Пожалуйста, войдите снова.");
    }

    if (response.ok && (!expectJson || response.status === 204)) {
        return null;
    }

    const contentType = response.headers.get("Content-Type") ?? "";
    const data = contentType.includes("json")
        ? await response.text().then((text) => JSON.parse(text, preserveLargeIntegers)).catch(() => null)
        : null;

    if (!response.ok) {
        let message = "Не удалось выполнить действие. Попробуйте ещё раз.";
        if (response.status >= 500) {
            message = connectionMessage;
        } else if (response.status === 401 && path === "/api/auth/login") {
            message = "Проверьте логин и пароль и попробуйте снова";
        } else if (response.status === 403) {
            message = "У вас нет прав для выполнения этого действия";
        } else if (requestErrorCodes.has(data?.code) && typeof data.message === "string" && data.message) {
            message = data.message;
        }
        throw new ApiError(response.status, message);
    }

    if (data === null) {
        throw new ApiError(response.status, "Не удалось получить данные. Попробуйте ещё раз.");
    }
    return data;
}
