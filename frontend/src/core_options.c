/* The options a Libretro core declares (v2, v1 or legacy variables), as the
 * host keeps them: each with its values and the one chosen. Internal to the
 * frontend. */
#include "core_options.h"

#include <stdlib.h>
#include <string.h>

static char *copy_string(const char *value) {
    if (!value) value = "";
    size_t size = strlen(value) + 1;
    char *result = (char *)malloc(size);
    if (result) memcpy(result, value, size);
    return result;
}

static char *copy_range(const char *start, size_t length) {
    char *result = (char *)malloc(length + 1);
    if (!result) return NULL;
    memcpy(result, start, length);
    result[length] = 0;
    return result;
}

static void free_option(raven_option *option) {
    for (size_t i = 0; i < option->value_count; ++i) {
        if (option->values) free(option->values[i]);
        if (option->labels) free(option->labels[i]);
    }
    free(option->values);
    free(option->labels);
    free(option->key);
    free(option->label);
    free(option->info);
    free(option->category);
    memset(option, 0, sizeof(*option));
}

static void free_options(raven_option *options, size_t count) {
    for (size_t i = 0; i < count; ++i) free_option(&options[i]);
    free(options);
}

raven_option *raven_options_find(const raven_option_table *table, const char *key) {
    if (!table || !key) return NULL;
    for (size_t i = 0; i < table->count; ++i)
        if (!strcmp(table->items[i].key, key)) return &table->items[i];
    return NULL;
}

int raven_options_find_value(const raven_option *option, const char *value, size_t *index) {
    if (!value) return 0;
    for (size_t i = 0; i < option->value_count; ++i) {
        if (!strcmp(option->values[i], value)) {
            *index = i;
            return 1;
        }
    }
    return 0;
}

/* Fills one option from what a core declared; NULL labels fall back to the
 * values, an unknown default to the first value. Returns 0 when out of memory. */
static int fill_option(raven_option *option, const char *key, const char *label,
                       const char *info, const char *category,
                       const char *const *values, const char *const *labels,
                       size_t count, const char *default_value) {
    option->key = copy_string(key);
    option->label = copy_string(label ? label : key);
    option->info = copy_string(info);
    option->category = copy_string(category);
    option->values = (char **)calloc(count, sizeof(char *));
    option->labels = (char **)calloc(count, sizeof(char *));
    if (!option->key || !option->label || !option->info || !option->category ||
        !option->values || !option->labels) return 0;
    option->value_count = count;
    for (size_t i = 0; i < count; ++i) {
        option->values[i] = copy_string(values[i]);
        option->labels[i] = copy_string(labels && labels[i] ? labels[i] : values[i]);
        if (!option->values[i] || !option->labels[i]) return 0;
    }
    if (!raven_options_find_value(option, default_value, &option->selected)) option->selected = 0;
    return 1;
}

/* Replaces the declared options; a value chosen before stays chosen when the
 * new declaration still offers it. */
static void replace_options(raven_option_table *table, raven_option *options, size_t count) {
    for (size_t i = 0; i < count; ++i) {
        const raven_option *previous = raven_options_find(table, options[i].key);
        size_t index;
        if (previous && raven_options_find_value(&options[i], previous->values[previous->selected], &index))
            options[i].selected = index;
    }
    free_options(table->items, table->count);
    table->items = options;
    table->count = count;
}

/* Options v2 (or v1, without categories): definitions end with a NULL key,
 * values with a NULL value. */
bool raven_options_declare_v2(raven_option_table *table, const struct retro_core_options_v2 *declared) {
    if (!declared || !declared->definitions) return false;
    raven_option *options = (raven_option *)calloc(RAVEN_MAX_OPTIONS, sizeof(raven_option));
    if (!options) return false;
    size_t count = 0;
    for (const struct retro_core_option_v2_definition *definition = declared->definitions;
         definition->key && count < RAVEN_MAX_OPTIONS; ++definition) {
        const char *values[RETRO_NUM_CORE_OPTION_VALUES_MAX];
        const char *labels[RETRO_NUM_CORE_OPTION_VALUES_MAX];
        size_t value_count = 0;
        while (value_count < RETRO_NUM_CORE_OPTION_VALUES_MAX && definition->values[value_count].value) {
            values[value_count] = definition->values[value_count].value;
            labels[value_count] = definition->values[value_count].label;
            ++value_count;
        }
        if (!value_count) continue;
        if (!fill_option(&options[count++], definition->key, definition->desc, definition->info,
                         definition->category_key, values, labels, value_count,
                         definition->default_value)) {
            free_options(options, count);
            return false;
        }
    }
    replace_options(table, options, count);
    return true;
}

bool raven_options_declare_v1(raven_option_table *table, const struct retro_core_option_definition *definitions) {
    if (!definitions) return false;
    raven_option *options = (raven_option *)calloc(RAVEN_MAX_OPTIONS, sizeof(raven_option));
    if (!options) return false;
    size_t count = 0;
    for (const struct retro_core_option_definition *definition = definitions;
         definition->key && count < RAVEN_MAX_OPTIONS; ++definition) {
        const char *values[RETRO_NUM_CORE_OPTION_VALUES_MAX];
        const char *labels[RETRO_NUM_CORE_OPTION_VALUES_MAX];
        size_t value_count = 0;
        while (value_count < RETRO_NUM_CORE_OPTION_VALUES_MAX && definition->values[value_count].value) {
            values[value_count] = definition->values[value_count].value;
            labels[value_count] = definition->values[value_count].label;
            ++value_count;
        }
        if (!value_count) continue;
        if (!fill_option(&options[count++], definition->key, definition->desc, definition->info,
                         NULL, values, labels, value_count, definition->default_value)) {
            free_options(options, count);
            return false;
        }
    }
    replace_options(table, options, count);
    return true;
}

/* Legacy variables: « Label; first|second|third », the first being the default. */
bool raven_options_declare_variables(raven_option_table *table, const struct retro_variable *variables) {
    if (!variables) return false;
    raven_option *options = (raven_option *)calloc(RAVEN_MAX_OPTIONS, sizeof(raven_option));
    if (!options) return false;
    size_t count = 0;
    for (const struct retro_variable *variable = variables;
         variable->key && count < RAVEN_MAX_OPTIONS; ++variable) {
        const char *text = variable->value ? variable->value : "";
        const char *separator = strchr(text, ';');
        if (!separator) continue;
        char *label = copy_range(text, (size_t)(separator - text));
        const char *list = separator + 1;
        while (*list == ' ') ++list;
        char *pieces[RETRO_NUM_CORE_OPTION_VALUES_MAX];
        size_t value_count = 0;
        int failed = !label;
        while (!failed && *list && value_count < RETRO_NUM_CORE_OPTION_VALUES_MAX) {
            const char *end = strchr(list, '|');
            const size_t length = end ? (size_t)(end - list) : strlen(list);
            if (length) {
                pieces[value_count] = copy_range(list, length);
                if (!pieces[value_count]) failed = 1; else ++value_count;
            }
            list = end ? end + 1 : list + length;
        }
        if (!failed && value_count &&
            !fill_option(&options[count++], variable->key, label, NULL, NULL,
                         (const char *const *)pieces, NULL, value_count, pieces[0]))
            failed = 1;
        for (size_t i = 0; i < value_count; ++i) free(pieces[i]);
        free(label);
        if (failed) {
            free_options(options, count);
            return false;
        }
    }
    replace_options(table, options, count);
    return true;
}

void raven_options_clear(raven_option_table *table) {
    free_options(table->items, table->count);
    table->items = NULL;
    table->count = 0;
}
