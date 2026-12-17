/*
 * Copyright 2018 MovingBlocks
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
package org.destinationsol;

import com.badlogic.gdx.files.FileHandle;
import org.destinationsol.game.SaveManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class IniReader {
    private final HashMap<String, String> values;

    public IniReader(String fileName, SolFileReader reader) {
        values = new HashMap<>();
        List<String> lines = reader != null ? reader.read(fileName) : fileToLines(fileName);
        initValueMap(lines);
    }

    public IniReader(BufferedReader reader) {
        values = new HashMap<>();
        List<String> lines = new ArrayList<>();

        try {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
        }

        initValueMap(lines);
    }

    public static void write(String fileName, Object... keysVals) {
        write(Path.of(SaveManager.getResourcePath(fileName)), keysVals);
    }

    public static void write(Path destination, Object... keysVals) {
        Map<String, Object> entries = new LinkedHashMap<>();
        for (int i = 0; i < keysVals.length; i += 2) {
            entries.put(keysVals[i].toString(), keysVals[i + 1]);
        }
        write(destination, entries);
    }

    static void write(String fileName, Map<String, ?> entries) {
        write(Path.of(SaveManager.getResourcePath(fileName)), entries);
    }

    private static void write(Path destination, Map<String, ?> entries) {
        StringBuilder stringBuilder = new StringBuilder();
        entries.forEach((key, value) -> stringBuilder.append(key).append('=').append(value).append('\n'));
        SaveFiles.replace(destination,
                output -> output.write(stringBuilder.toString().getBytes(StandardCharsets.UTF_8)));
    }

    private void initValueMap(List<String> lines) {
        for (String line : lines) {
            int commentStart = line.indexOf('#');
            String setting = commentStart < 0 ? line : line.substring(0, commentStart);
            String[] sides = setting.split("=", 2);
            if (sides.length < 2 || sides[1].isEmpty()) {
                continue;
            }
            String key = sides[0].trim();
            String val = sides[1].trim();
            values.put(key, val);
        }
    }

    private List<String> fileToLines(String fileName) {
        FileHandle file = new FileHandle(new File(SaveManager.getResourcePath(fileName)));

        ArrayList<String> res = new ArrayList<>();
        if (!file.exists()) {
            return res;
        }

        Collections.addAll(res, file.readString(StandardCharsets.UTF_8.name()).split("\n"));

        return res;
    }

    public String getString(String key, String defaultValue) {
        Optional<String> stringOptional = Optional.ofNullable(values.get(key));
        return stringOptional.orElse(defaultValue);
    }

    public int getInt(String key, int defaultValue) {
        Optional<String> stringOptional = Optional.ofNullable(values.get(key));
        try {
            return stringOptional.map(Integer::parseInt).orElse(defaultValue);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        Optional<String> stringOptional = Optional.ofNullable(values.get(key));
        Optional<Boolean> booleanOptional = stringOptional.filter(s -> s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false")).map(s -> s.equalsIgnoreCase("true"));
        return booleanOptional.orElse(defaultValue);
    }

    public float getFloat(String key, float defaultValue) {
        Optional<String> stringOptional = Optional.ofNullable(values.get(key));
        try {
            return stringOptional.map(Float::parseFloat).orElse(defaultValue);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
