import { localizeValidation, readToken, request, signOut } from "./api.js";

const statusLabels = new Map([
    ["DRAFT", "Черновик"],
    ["ON_REVIEW", "На согласовании"],
    ["APPROVED", "Утверждён"],
    ["REJECTED", "Отклонён"],
    ["ARCHIVED", "В архиве"]
]);
const versionCreatable = new Set(["DRAFT", "APPROVED", "REJECTED"]);
const versionHints = new Map([
    ["ON_REVIEW", "Документ уже находится на согласовании"],
    ["REJECTED", "Эта версия отклонена. Создайте новую версию с исправлениями"],
    ["ARCHIVED", "Документ находится в архиве."]
]);
const maxId = 9_223_372_036_854_775_807n;

const rows = document.querySelector("#document-rows");
const tableScroll = document.querySelector("#table-scroll");
const tableStatus = document.querySelector("#table-status");
const documentNotice = document.querySelector("#document-notice");
const createDialog = document.querySelector("#create-document-dialog");
const createForm = document.querySelector("#create-document-form");
const createMessage = document.querySelector("#create-document-message");
const versionForm = document.querySelector("#create-version-form");
const versionDocument = document.querySelector("#version-document");
const versionButton = versionForm.querySelector('button[type="submit"]');
const versionAvailability = document.querySelector("#version-availability");
const versionMessage = document.querySelector("#version-message");
const versionRows = document.querySelector("#version-rows");
const versionsScroll = document.querySelector("#versions-scroll");
const versionsStatus = document.querySelector("#versions-status");
const reviewMessage = document.querySelector("#review-message");
const rejectDialog = document.querySelector("#reject-dialog");
const rejectForm = document.querySelector("#reject-form");
const rejectVersionLabel = document.querySelector("#reject-version-label");
const rejectMessage = document.querySelector("#reject-message");
const versionDateFormat = new Intl.DateTimeFormat("ru-RU", { dateStyle: "short", timeStyle: "short" });

let latestListRequest = 0;
let latestVersionsRequest = 0;
let versionToReject;

function showMessage(element, message = "", kind = "error") {
    element.textContent = message;
    element.dataset.kind = kind;
    element.hidden = !message;
}

function readId(value) {
    const id = String(value ?? "").trim();
    if (!/^[1-9][0-9]{0,18}$/.test(id) || BigInt(id) > maxId) {
        throw new Error("Не удалось выбрать запись. Обновите страницу и попробуйте ещё раз.");
    }
    return id;
}

function post(path, body) {
    return request(path, { method: "POST", body });
}

function updateVersionControls() {
    versionDocument.disabled = versionDocument.options.length < 2;
    const status = versionDocument.selectedOptions[0]?.dataset.status;
    versionButton.disabled = !versionCreatable.has(status) || versionForm.dataset.busy === "true";
    showMessage(versionAvailability, versionHints.get(status), "warning");
}

function textCell(text) {
    const cell = document.createElement("td");
    cell.textContent = text;
    return cell;
}

function renderDocuments(documents, preferredDocumentId) {
    const selectedId = String(preferredDocumentId ?? versionDocument.value);
    const entries = document.createDocumentFragment();
    const options = document.createDocumentFragment();
    options.append(new Option("Выберите документ", ""));

    for (const item of documents) {
        const id = String(item.id);
        const row = document.createElement("tr");
        const nameCell = document.createElement("td");
        const nameButton = document.createElement("button");
        nameButton.type = "button";
        nameButton.className = "document-name";
        nameButton.textContent = item.title;
        nameButton.dataset.documentId = id;
        nameButton.setAttribute("aria-pressed", String(id === selectedId));
        nameButton.addEventListener("click", () => selectDocument(id));
        nameCell.append(nameButton);

        const statusCell = document.createElement("td");
        const badge = document.createElement("span");
        badge.className = "status-badge";
        badge.dataset.status = statusLabels.has(item.status) ? item.status : "UNKNOWN";
        badge.textContent = statusLabels.get(item.status) ?? "Статус неизвестен";
        statusCell.append(badge);

        row.append(textCell(id), nameCell, statusCell);
        entries.append(row);
        const option = new Option(`${item.title} · #${id}`, id);
        option.dataset.status = item.status;
        options.append(option);
    }

    rows.replaceChildren(entries);
    versionDocument.replaceChildren(options);
    if (documents.some((item) => String(item.id) === selectedId)) {
        versionDocument.value = selectedId;
    }

    const documentsAvailable = documents.length > 0;
    tableScroll.hidden = !documentsAvailable;
    updateVersionControls();
    showMessage(tableStatus, documentsAvailable ? `Документов: ${documents.length}` : "Документов пока нет.", "neutral");
}

async function loadDocuments(preferredDocumentId) {
    const listRequest = ++latestListRequest;
    try {
        const documents = await request("/api/documents");
        if (!Array.isArray(documents)) {
            throw new Error("Не удалось загрузить документы. Попробуйте ещё раз.");
        }
        if (listRequest === latestListRequest) {
            const previousDocumentId = versionDocument.value;
            renderDocuments(documents, preferredDocumentId);
            if (previousDocumentId !== versionDocument.value) {
                await selectDocument(versionDocument.value);
            }
        }
    } catch (error) {
        if (listRequest === latestListRequest) {
            showMessage(tableStatus, error.message);
        }
    }
}

function selectDocument(documentId) {
    versionDocument.value = documentId;
    for (const button of rows.querySelectorAll(".document-name")) {
        button.setAttribute("aria-pressed", String(button.dataset.documentId === documentId));
    }
    updateVersionControls();
    showMessage(reviewMessage);
    return loadVersions(documentId);
}

function versionActionButtons(documentId, version, isLatest) {
    const actions = document.createElement("div");
    actions.className = "button-row version-actions";
    if (!isLatest) {
        actions.title = "Действия доступны для последней версии.";
    }

    const status = versionDocument.selectedOptions[0]?.dataset.status;
    for (const [action, label, style] of [
        ["submit", "На согласование", "primary"],
        ["approve", "Утвердить", "secondary"],
        ["reject", "Отклонить", "danger"]
    ]) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = `button button-${style}`;
        button.textContent = label;
        button.disabled = !isLatest || status !== (action === "submit" ? "DRAFT" : "ON_REVIEW");
        button.addEventListener("click", () => reviewVersion(documentId, version, action, actions));
        actions.append(button);
    }
    return actions;
}

function renderVersions(documentId, versions) {
    const entries = document.createDocumentFragment();
    for (const [index, version] of versions.entries()) {
        const row = document.createElement("tr");
        const content = textCell(version.content);
        content.className = "version-content";
        const createdAt = new Date(version.createdAt);
        const date = textCell(Number.isNaN(createdAt.getTime()) ? "—" : versionDateFormat.format(createdAt));
        const actions = document.createElement("td");
        actions.append(versionActionButtons(documentId, version, index === 0));
        row.append(textCell(`№ ${version.versionNumber}`), content, date, actions);
        entries.append(row);
    }
    versionRows.replaceChildren(entries);
    versionsScroll.hidden = versions.length === 0;
    showMessage(versionsStatus, versions.length ? `Версий: ${versions.length}` : "У документа пока нет версий.", "neutral");
}

async function loadVersions(documentId) {
    if (documentId !== versionDocument.value) {
        return;
    }
    const versionRequest = ++latestVersionsRequest;
    versionRows.replaceChildren();
    versionsScroll.hidden = true;
    showMessage(versionsStatus, documentId ? "Загрузка версий…" : "Выберите документ.", "neutral");
    if (!documentId) {
        return;
    }

    try {
        const versions = await request(`/api/documents/${readId(documentId)}/versions`);
        if (!Array.isArray(versions)) {
            throw new Error("Не удалось загрузить версии. Попробуйте ещё раз.");
        }
        if (versionRequest === latestVersionsRequest) {
            renderVersions(documentId, versions);
        }
    } catch (error) {
        if (versionRequest === latestVersionsRequest) {
            showMessage(versionsStatus, error.message);
        }
    }
}

async function runAction(controls, message, action) {
    if (controls.dataset.busy === "true") {
        return;
    }
    controls.dataset.busy = "true";
    const buttons = [...controls.querySelectorAll("button:not(:disabled)")];
    for (const button of buttons) {
        button.disabled = true;
    }
    showMessage(message);

    try {
        await action();
    } catch (error) {
        showMessage(message, error.message, error.status === 409 ? "warning" : "error");
    } finally {
        delete controls.dataset.busy;
        for (const button of buttons) {
            button.disabled = false;
        }
        updateVersionControls();
    }
}

function bindDialog(dialog, form) {
    localizeValidation(form);
    dialog.querySelector("[data-close-dialog]").addEventListener("click", () => dialog.close());
    dialog.addEventListener("cancel", (event) => {
        if (form.dataset.busy === "true") {
            event.preventDefault();
        }
    });
}

bindDialog(createDialog, createForm);
bindDialog(rejectDialog, rejectForm);
versionDocument.addEventListener("change", () => selectDocument(versionDocument.value));
document.querySelector("#logout-button").addEventListener("click", () => signOut());
document.querySelector("#open-create-dialog").addEventListener("click", () => {
    showMessage(createMessage);
    createDialog.showModal();
});

createForm.addEventListener("submit", (event) => {
    event.preventDefault();
    runAction(createForm, createMessage, async () => {
        const fields = new FormData(createForm);
        const title = fields.get("title").trim();
        if (!title) {
            throw new Error("Введите название документа.");
        }
        const { projectId } = await request("/api/projects/default");

        const createdDocument = await post("/api/documents", {
            projectId: readId(projectId),
            title
        });

        createForm.reset();
        createDialog.close();
        showMessage(documentNotice, "Документ успешно создан!", "success");
        await loadDocuments(createdDocument.id);
    });
});

versionForm.addEventListener("submit", (event) => {
    event.preventDefault();
    runAction(versionForm, versionMessage, async () => {
        const fields = new FormData(versionForm);
        const documentId = readId(fields.get("documentId"));
        await post(`/api/documents/${documentId}/versions`, {
            content: fields.get("content")
        });

        versionForm.elements.content.value = "";
        showMessage(reviewMessage);
        showMessage(versionMessage, "Новая версия сохранена!", "success");
        await refreshDocument(documentId);
    });
});

async function refreshDocument(documentId) {
    await loadDocuments();
    await loadVersions(documentId);
}

function reviewVersion(documentId, version, action, controls) {
    if (action === "reject") {
        versionToReject = { documentId, version };
        rejectVersionLabel.textContent = `Версия № ${version.versionNumber}`;
        rejectForm.reset();
        showMessage(rejectMessage);
        rejectDialog.showModal();
        return;
    }

    runAction(controls, reviewMessage, async () => {
        await post(`/api/versions/${readId(version.id)}/${action}`);
        const message = action === "submit"
            ? "Документ отправлен на согласование!"
            : "Документ успешно согласован!";
        showMessage(reviewMessage, message, "success");
        await refreshDocument(documentId);
    });
}

rejectForm.addEventListener("submit", (event) => {
    event.preventDefault();
    runAction(rejectForm, rejectMessage, async () => {
        const comment = new FormData(rejectForm).get("comment").trim();
        if (!comment) {
            throw new Error("Пожалуйста, укажите причину отклонения");
        }
        const { documentId, version } = versionToReject;
        await post(`/api/versions/${readId(version.id)}/reject`, { comment });

        rejectDialog.close();
        showMessage(reviewMessage, "Версия отклонена. Комментарий сохранён.", "success");
        await refreshDocument(documentId);
    });
});

if (readToken()) {
    loadDocuments();
} else {
    signOut();
}
