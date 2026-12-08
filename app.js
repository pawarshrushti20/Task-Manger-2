const form = document.getElementById("task-form");
const titleInput = document.getElementById("task-title");
const taskList = document.getElementById("task-list");
const message = document.getElementById("message");
const emptyState = document.getElementById("empty-state");
const taskCount = document.getElementById("task-count");

function showError(text = "") {
    message.textContent = text;
}

async function api(url, options = {}) {
    const response = await fetch(url, {
        headers: { "Content-Type": "application/json", ...(options.headers || {}) },
        ...options
    });
    if (!response.ok) {
        let errorText = `Request failed (${response.status}).`;
        try {
            const body = await response.json();
            errorText = body.error || body.message || errorText;
        } catch (_) {}
        throw new Error(errorText);
    }
    if (response.status === 204) return null;
    return response.json();
}

function renderTasks(tasks) {
    taskList.replaceChildren();
    emptyState.hidden = tasks.length > 0;
    const remaining = tasks.filter(task => !task.completed).length;
    taskCount.textContent = `${remaining} remaining · ${tasks.length} total`;

    tasks.forEach(task => {
        const item = document.createElement("li");
        item.className = `task-item${task.completed ? " completed" : ""}`;

        const checkbox = document.createElement("input");
        checkbox.type = "checkbox";
        checkbox.checked = task.completed;
        checkbox.setAttribute("aria-label", `Mark ${task.title} ${task.completed ? "incomplete" : "complete"}`);
        checkbox.addEventListener("change", async () => {
            try {
                showError();
                await api(`/tasks/${encodeURIComponent(task.id)}`, {
                    method: "PATCH",
                    body: JSON.stringify({ completed: checkbox.checked })
                });
                await loadTasks();
            } catch (error) {
                showError(error.message);
                await loadTasks();
            }
        });

        const title = document.createElement("span");
        title.className = "task-title";
        title.textContent = task.title;

        const deleteButton = document.createElement("button");
        deleteButton.className = "delete-button";
        deleteButton.type = "button";
        deleteButton.textContent = "Delete";
        deleteButton.addEventListener("click", async () => {
            try {
                showError();
                await api(`/tasks/${encodeURIComponent(task.id)}`, { method: "DELETE" });
                await loadTasks();
            } catch (error) {
                showError(error.message);
            }
        });

        item.append(checkbox, title, deleteButton);
        taskList.append(item);
    });
}

async function loadTasks() {
    try {
        const tasks = await api("/tasks");
        renderTasks(tasks);
    } catch (error) {
        showError(error.message);
    }
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    const title = titleInput.value;
    if (!title.trim()) {
        showError("Please enter a task title.");
        titleInput.focus();
        return;
    }
    try {
        showError();
        await api("/tasks", { method: "POST", body: JSON.stringify({ title }) });
        titleInput.value = "";
        await loadTasks();
        titleInput.focus();
    } catch (error) {
        showError(error.message);
    }
});

loadTasks();
