package com.example.taskmanager.service;

import com.example.taskmanager.model.Task;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@Service
public class TaskService {
    private final ObjectMapper mapper;
    private final Path storageFile;
    private final List<Task> tasks = new ArrayList<>();

    public TaskService(ObjectMapper mapper,
                       @Value("${app.storage-file:data/tasks.json}") String storageFile) {
        this.mapper = mapper;
        this.storageFile = Paths.get(storageFile).toAbsolutePath().normalize();
    }

    @PostConstruct
    public synchronized void loadTasks() {
        try {
            Path parent = storageFile.getParent();
            if (parent != null) Files.createDirectories(parent);
            if (Files.exists(storageFile)) {
                List<Task> saved = mapper.readValue(storageFile.toFile(),
                        new TypeReference<List<Task>>() {});
                tasks.clear();
                if (saved != null) tasks.addAll(saved);
            } else {
                saveTasks();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not load task data from " + storageFile, e);
        }
    }

    public synchronized List<Task> getAll() {
        return new ArrayList<>(tasks);
    }

    public synchronized Task create(String title) {
        String cleanTitle = title.trim();
        Task task = new Task(UUID.randomUUID().toString(), cleanTitle, false);
        tasks.add(task);
        saveTasks();
        return task;
    }

    public synchronized Optional<Task> update(String id, Map<String, Object> changes) {
        Optional<Task> found = tasks.stream().filter(t -> t.getId().equals(id)).findFirst();
        if (found.isEmpty()) return Optional.empty();

        Task task = found.get();
        if (changes.containsKey("title")) {
            Object value = changes.get("title");
            if (!(value instanceof String title) || title.trim().isEmpty()) {
                throw new IllegalArgumentException("Title must not be blank.");
            }
            task.setTitle(title.trim());
        }
        if (changes.containsKey("completed")) {
            Object value = changes.get("completed");
            if (!(value instanceof Boolean completed)) {
                throw new IllegalArgumentException("Completed must be true or false.");
            }
            task.setCompleted(completed);
        }
        if (!changes.containsKey("title") && !changes.containsKey("completed")) {
            throw new IllegalArgumentException("Provide title or completed to update.");
        }
        saveTasks();
        return Optional.of(task);
    }

    public synchronized boolean delete(String id) {
        boolean removed = tasks.removeIf(task -> task.getId().equals(id));
        if (removed) saveTasks();
        return removed;
    }

    private void saveTasks() {
        try {
            Path tempFile = storageFile.resolveSibling(storageFile.getFileName() + ".tmp");
            mapper.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), tasks);
            try {
                Files.move(tempFile, storageFile, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tempFile, storageFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not save task data.", e);
        }
    }
}
