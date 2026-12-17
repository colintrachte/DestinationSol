/*
 * Copyright 2020 The Terasology Foundation
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.destinationsol.entitysystem;

import com.google.common.collect.Lists;
import com.google.protobuf.ByteString;
import org.destinationsol.Const;
import org.destinationsol.SaveFiles;
import org.destinationsol.game.SaveManager;
import org.destinationsol.modules.ModuleManager;
import org.destinationsol.protobuf.EntityData;
import org.terasology.gestalt.assets.ResourceUrn;
import org.terasology.gestalt.entitysystem.component.Component;
import org.terasology.gestalt.entitysystem.entity.EntityManager;
import org.terasology.gestalt.entitysystem.entity.EntityRef;

import javax.inject.Inject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class SerialisationManager {

    private EntityManager entityManager;
    private Map<String, Class<? extends Component>> classLookup = new HashMap<>();

    @Inject
    public SerialisationManager(EntitySystemManager entitySystemManager, ModuleManager moduleManager) {
        this.entityManager = entitySystemManager.getEntityManager();
        for(Class<? extends Component> componentClass: moduleManager.getEnvironment().getSubtypesOf(Component.class)) {
            classLookup.put(componentClass.getName(), componentClass);
        }
    }

    public void serialise() throws IllegalArgumentException, IllegalAccessException, IOException {

        serialise(Path.of(SaveManager.getResourcePath("")));
    }

    public void serialise(Path directory) throws IllegalAccessException, IOException {
        EntityData.EntityStore.Builder storeBuilder = EntityData.EntityStore.newBuilder();
        for (EntityRef entity : entityManager.allEntities()) {
            if (entity.getId() == -1) {
                continue;
            }
            EntityData.Entity.Builder entityBuilder = EntityData.Entity.newBuilder();
            entityBuilder.setId(entity.getId());

            for (Component component : entity.getAllComponents().values()) {
                EntityData.Component.Builder componentBuilder = EntityData.Component.newBuilder();
                componentBuilder.setTypeName(component.getClass().getName());

                for (Field field : component.getClass().getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers())) {
                        continue;
                    }
                    field.setAccessible(true);

                    if (field.get(component) == null) {
                        continue;
                    }
                    String value = "";
                    switch (field.getType().toString()) {
                    case "double":
                        value = String.valueOf((double) field.get(component));
                        break;
                    case "float":
                        value = String.valueOf((float) field.get(component));
                        break;
                    case "int":
                        value = String.valueOf((int) field.get(component));
                        break;
                    case "long":
                        value = String.valueOf((long) field.get(component));
                        break;
                    case "boolean":
                        value = String.valueOf((boolean) field.get(component));
                        break;
                    case "class java.lang.String":
                        value = (String) field.get(component);
                        break;
                    case "class org.terasology.gestalt.assets.ResourceUrn":
                        value = ((ResourceUrn) field.get(component)).toString();
                        break;
                    default:
                        continue;
                    }
                    EntityData.Field.Builder fieldBuilder = EntityData.Field.newBuilder();
                    fieldBuilder.setName(field.getName());
                    fieldBuilder.setType(field.getType().toString());
                    fieldBuilder.setValue(ByteString.copyFromUtf8(value));
                    componentBuilder.addField(fieldBuilder);
                }
                entityBuilder.addComponent(componentBuilder);
            }
            storeBuilder.addEntity(entityBuilder);
        }

        SaveFiles.replace(directory.resolve(Const.ENTITY_SAVE_FILE), storeBuilder.build()::writeTo);
    }

    public void deserialise() throws IOException, ClassNotFoundException, ReflectiveOperationException {
        Path file = Path.of(SaveManager.getResourcePath(Const.ENTITY_SAVE_FILE));
        if (!Files.exists(file)) {
            return;
        }
        EntityData.EntityStore store;
        try (FileInputStream input = new FileInputStream(file.toFile())) {
            store = EntityData.EntityStore.parseFrom(input);
        }

        for (EntityData.Entity entity : store.getEntityList()) {
            Collection<Component> componentsToAdd = Lists.newArrayList();

            for (EntityData.Component component : entity.getComponentList()) {
                Class<?> componentClass = classLookup.get(component.getTypeName());
                if (componentClass == null) {
                    // A save can include components supplied by an absent optional module.
                    continue;
                }
                Component<?> componentObject = (Component<?>) componentClass.getDeclaredConstructor().newInstance();

                for (EntityData.Field field : component.getFieldList()) {
                    Field componentObjectField = componentClass.getDeclaredField(field.getName());
                    componentObjectField.setAccessible(true);

                    String value = field.getValue().toStringUtf8();
                    switch (field.getType()) {
                    case "double":
                        componentObjectField.set(componentObject, Double.valueOf(value));
                        break;
                    case "float":
                        componentObjectField.set(componentObject, Float.valueOf(value));
                        break;
                    case "int":
                        componentObjectField.set(componentObject, Integer.valueOf(value));
                        break;
                    case "long":
                        componentObjectField.set(componentObject, Long.valueOf(value));
                        break;
                    case "boolean":
                        componentObjectField.set(componentObject, Boolean.valueOf(value));
                        break;
                    case "class java.lang.String":
                        componentObjectField.set(componentObject, value);
                        break;
                    case "class org.terasology.gestalt.assets.ResourceUrn":
                        componentObjectField.set(componentObject, new ResourceUrn(value));
                        break;
                    default:
                        break;
                    }
                }
                componentsToAdd.add(componentObject);
            }
            if (!componentsToAdd.isEmpty()) {
                entityManager.createEntity(componentsToAdd);
            }
        }
    }
}
