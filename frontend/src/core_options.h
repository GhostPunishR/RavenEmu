#ifndef RAVENEMU_CORE_OPTIONS_H
#define RAVENEMU_CORE_OPTIONS_H

/* The options the open core declared, internal to the frontend: the Libretro
 * host keeps one table and answers the core's GET_VARIABLE from it. */
#include <libretro.h>

#include <stdbool.h>
#include <stddef.h>

/* A declared core option and the index of its current value. */
typedef struct raven_option {
    char *key;
    char *label;
    char *info;
    char *category;
    size_t value_count;
    char **values;
    char **labels;
    size_t selected;
} raven_option;

/* Bounds on what a core may declare; RavenCore declares about a dozen. */
#define RAVEN_MAX_OPTIONS 128

typedef struct raven_option_table {
    raven_option *items;
    size_t count;
} raven_option_table;

/* The option of that key, or NULL. */
raven_option *raven_options_find(const raven_option_table *table, const char *key);
/* 1 and its index when the option offers that value. */
int raven_options_find_value(const raven_option *option, const char *value, size_t *index);

/* A declaration replaces the table; a value chosen before stays chosen when
 * the new declaration still offers it. False when malformed or out of memory,
 * the table then unchanged. */
bool raven_options_declare_v2(raven_option_table *table, const struct retro_core_options_v2 *declared);
bool raven_options_declare_v1(raven_option_table *table,
                              const struct retro_core_option_definition *definitions);
bool raven_options_declare_variables(raven_option_table *table, const struct retro_variable *variables);

/* Frees every option; the table is empty after. */
void raven_options_clear(raven_option_table *table);

#endif
