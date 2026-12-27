#include "gles2_renderer.h"
#include <GLES2/gl2.h>
#include <limits.h>
#include <stdio.h>
#include <string.h>

#define CHECK(c) do { if (!(c)) { fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #c); return 1; } } while (0)
#define UNUSED(x) (void)(x)

static int image_calls, sub_calls, draw_calls, clear_calls;
static int delete_shader_calls, delete_program_calls, delete_texture_calls;
static int compile_ok = 1, link_ok = 1, locations_ok = 1;
static int fail_image, fail_sub, texture_limit = 2048;
static GLenum error_code;
static GLuint next_name = 1;
static GLint viewport[4], unpack_alignment, mag_filter, min_filter, wrap_s, wrap_t;
static GLfloat uv[8];
static GLfloat brightness_value, contrast_value, effect_value, source_size[2], output_size[2];
static int uniform_calls;
static uint8_t rgba[240 * 160 * 4];

GLuint glCreateShader(GLenum type) { UNUSED(type); return next_name++; }
void glShaderSource(GLuint shader, GLsizei count, const GLchar *const *source, const GLint *length) {
    UNUSED(shader); UNUSED(count); UNUSED(source); UNUSED(length);
}
void glCompileShader(GLuint shader) { UNUSED(shader); }
void glGetShaderiv(GLuint shader, GLenum pname, GLint *params) { UNUSED(shader); UNUSED(pname); *params = compile_ok; }
GLuint glCreateProgram(void) { return next_name++; }
void glAttachShader(GLuint program, GLuint shader) { UNUSED(program); UNUSED(shader); }
void glLinkProgram(GLuint program) { UNUSED(program); }
void glGetProgramiv(GLuint program, GLenum pname, GLint *params) { UNUSED(program); UNUSED(pname); *params = link_ok; }
GLint glGetAttribLocation(GLuint program, const GLchar *name) {
    UNUSED(program); return locations_ok ? (!strcmp(name, "VertexCoord") ? 0 : 1) : -1;
}
GLint glGetUniformLocation(GLuint program, const GLchar *name) {
    UNUSED(program);
    if (!locations_ok) return -1;
    return !strcmp(name, "Brightness") ? 4 : !strcmp(name, "Contrast") ? 5 : !strcmp(name, "Effect") ? 6
        : !strcmp(name, "SourceSize") ? 7 : !strcmp(name, "OutputSize") ? 8 : 2;
}
void glGetIntegerv(GLenum pname, GLint *data) { UNUSED(pname); *data = texture_limit; }
void glGenTextures(GLsizei n, GLuint *textures) { for (int i = 0; i < n; i++) textures[i] = next_name++; }
void glDeleteShader(GLuint shader) { UNUSED(shader); delete_shader_calls++; }
void glDeleteProgram(GLuint program) { UNUSED(program); delete_program_calls++; }
void glDeleteTextures(GLsizei n, const GLuint *textures) { UNUSED(textures); delete_texture_calls += n; }
void glTexParameteri(GLenum target, GLenum pname, GLint param) {
    UNUSED(target);
    if (pname == GL_TEXTURE_MAG_FILTER) mag_filter = param;
    else if (pname == GL_TEXTURE_MIN_FILTER) min_filter = param;
    else if (pname == GL_TEXTURE_WRAP_S) wrap_s = param;
    else if (pname == GL_TEXTURE_WRAP_T) wrap_t = param;
}
void glPixelStorei(GLenum pname, GLint param) { UNUSED(pname); unpack_alignment = param; }
void glTexImage2D(GLenum target, GLint level, GLint internalformat, GLsizei width, GLsizei height,
                  GLint border, GLenum format, GLenum type, const void *pixels) {
    UNUSED(target); UNUSED(level); UNUSED(internalformat); UNUSED(width); UNUSED(height);
    UNUSED(border); UNUSED(format); UNUSED(type); UNUSED(pixels);
    image_calls++; if (fail_image) { fail_image = 0; error_code = GL_OUT_OF_MEMORY; }
}
void glTexSubImage2D(GLenum target, GLint level, GLint xoffset, GLint yoffset, GLsizei width,
                     GLsizei height, GLenum format, GLenum type, const void *pixels) {
    UNUSED(target); UNUSED(level); UNUSED(xoffset); UNUSED(yoffset); UNUSED(width); UNUSED(height);
    UNUSED(format); UNUSED(type); UNUSED(pixels);
    sub_calls++; if (fail_sub) { fail_sub = 0; error_code = GL_OUT_OF_MEMORY; }
}
void glActiveTexture(GLenum texture) { UNUSED(texture); }
void glBindTexture(GLenum target, GLuint texture) { UNUSED(target); UNUSED(texture); }
GLenum glGetError(void) { GLenum error = error_code; error_code = GL_NO_ERROR; return error; }
static GLfloat clear_color[4] = {-1.f, -1.f, -1.f, -1.f};
void glClearColor(GLfloat red, GLfloat green, GLfloat blue, GLfloat alpha) {
    clear_color[0] = red; clear_color[1] = green; clear_color[2] = blue; clear_color[3] = alpha;
}
void glClear(GLbitfield mask) { UNUSED(mask); clear_calls++; }
void glViewport(GLint x, GLint y, GLsizei width, GLsizei height) { viewport[0]=x; viewport[1]=y; viewport[2]=width; viewport[3]=height; }
void glUseProgram(GLuint program) { UNUSED(program); }
void glUniform1i(GLint location, GLint value) { UNUSED(location); UNUSED(value); }
void glUniform1f(GLint location, GLfloat value) {
    uniform_calls++;
    if (location == 4) brightness_value = value;
    if (location == 5) contrast_value = value;
    if (location == 6) effect_value = value;
}
void glUniform2f(GLint location, GLfloat x, GLfloat y) {
    if (location == 7) { source_size[0] = x; source_size[1] = y; }
    if (location == 8) { output_size[0] = x; output_size[1] = y; }
}
void glUniformMatrix4fv(GLint location, GLsizei count, GLboolean transpose, const GLfloat *value) {
    UNUSED(location); UNUSED(count); UNUSED(transpose); UNUSED(value);
}
void glBindBuffer(GLenum target, GLuint buffer) { UNUSED(target); UNUSED(buffer); }
void glEnableVertexAttribArray(GLuint index) { UNUSED(index); }
void glVertexAttribPointer(GLuint index, GLint size, GLenum type, GLboolean normalized,
                           GLsizei stride, const void *pointer) {
    UNUSED(size); UNUSED(type); UNUSED(normalized); UNUSED(stride);
    if (index == 1) memcpy(uv, pointer, sizeof(uv));
}
void glDrawArrays(GLenum mode, GLint first, GLsizei count) { UNUSED(mode); UNUSED(first); UNUSED(count); draw_calls++; }
void glDisableVertexAttribArray(GLuint index) { UNUSED(index); }

static void counters(void) {
    image_calls = sub_calls = draw_calls = clear_calls = 0;
    delete_shader_calls = delete_program_calls = delete_texture_calls = 0;
    uniform_calls = 0;
    error_code = GL_NO_ERROR;
    memset(viewport, 0, sizeof(viewport));
}

static void fresh(void) {
    compile_ok = link_ok = locations_ok = 1;
    texture_limit = 2048;
    fail_image = fail_sub = 0;
    counters();
    raven_video_set_options(0, 0, 100);
    raven_video_init_gl();
    counters();
}

static int allocation_updates_and_duplicate(void) {
    fresh();
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(image_calls == 1 && sub_calls == 0 && draw_calls == 1);
    CHECK(unpack_alignment == 4 && mag_filter == GL_NEAREST && min_filter == GL_NEAREST);
    CHECK(wrap_s == GL_CLAMP_TO_EDGE && wrap_t == GL_CLAMP_TO_EDGE);
    /* Black around the picture, which sits at the top, as in the beta. */
    CHECK(clear_color[0] == 0.f && clear_color[1] == 0.f && clear_color[2] == 0.f && clear_color[3] == 1.f);
    CHECK(viewport[0] == 0 && viewport[1] == 200 && viewport[2] == 600 && viewport[3] == 400);
    CHECK(uv[0] == 0.f && uv[1] == 1.f && uv[4] == 0.f && uv[5] == 0.f);
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(image_calls == 1 && sub_calls == 1 && draw_calls == 2);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(image_calls == 1 && sub_calls == 1 && draw_calls == 3 && clear_calls == 3);
    return 0;
}

static int resize_and_context_lifecycle(void) {
    fresh();
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    raven_video_draw(rgba, 160, 144, 0, 320, 480);
    CHECK(image_calls == 2 && sub_calls == 0);
    CHECK(viewport[0] == 0 && viewport[1] == 192 && viewport[2] == 320 && viewport[3] == 288);
    raven_video_reset();
    CHECK(delete_texture_calls == 0);
    raven_video_draw(rgba, 160, 144, 0, 320, 480);
    CHECK(image_calls == 3);
    raven_video_init_gl();
    CHECK(delete_texture_calls == 0); /* Old names belong to the old context. */
    raven_video_draw(rgba, 160, 144, 0, 320, 480);
    CHECK(image_calls == 4 && draw_calls == 4);
    return 0;
}

static int invalid_frames_and_limits_clear_without_old_image(void) {
    fresh();
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    counters();
    raven_video_draw(NULL, 240, 160, 1, 600, 600);
    raven_video_draw(rgba, 0, 160, 1, 600, 600);
    raven_video_draw(rgba, UINT_MAX, 160, 1, 600, 600);
    raven_video_draw(rgba, 240, 160, 1, 0, 600);
    CHECK(clear_calls == 4 && image_calls == 0 && sub_calls == 0 && draw_calls == 0);
    texture_limit = 128;
    raven_video_init_gl();
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(image_calls == 0 && draw_calls == 0);
    return 0;
}

static int shader_failures_and_upload_failures_retry(void) {
    fresh();
    compile_ok = 0;
    raven_video_init_gl();
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(image_calls == 0 && draw_calls == 0 && delete_shader_calls >= 2);
    compile_ok = 1;
    link_ok = 0;
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(image_calls == 0 && delete_program_calls >= 1);
    link_ok = 1;
    locations_ok = 0;
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(image_calls == 0);
    locations_ok = 1;
    fail_image = 1;
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(image_calls == 1 && draw_calls == 0);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(image_calls == 2 && draw_calls == 1);
    fail_sub = 1;
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(sub_calls == 1 && draw_calls == 1);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(sub_calls == 2 && draw_calls == 2);
    return 0;
}

static int viewport_extremes_do_not_overflow(void) {
    fresh();
    raven_video_draw(rgba, 160, 144, 1, INT_MAX, 1);
    CHECK(viewport[0] == (INT_MAX - 1) / 2 && viewport[1] == 0);
    CHECK(viewport[2] == 1 && viewport[3] == 1);
    raven_video_draw(rgba, 160, 144, 0, 1, INT_MAX);
    CHECK(viewport[0] == 0 && viewport[1] == INT_MAX - 1);
    CHECK(viewport[2] == 1 && viewport[3] == 1);
    return 0;
}

/* A Nintendo 64 picture fills a 4:3 television, whatever its points. */
static int television_pictures_are_stretched(void) {
    fresh();
    raven_video_set_aspect_ratio(4.0 / 3.0);
    raven_video_draw(rgba, 240, 160, 1, 1080, 1400);
    CHECK(viewport[0] == 0 && viewport[1] == 590 && viewport[2] == 1080 && viewport[3] == 810);
    raven_video_draw(rgba, 240, 160, 0, 2400, 1080);
    CHECK(viewport[0] == 480 && viewport[1] == 0 && viewport[2] == 1440 && viewport[3] == 1080);
    CHECK(source_size[0] == 240.f && source_size[1] == 160.f && output_size[0] == 1440.f);
    raven_video_set_options(1, 0, 100);  /* whole lines: 5 times 160, not 5.06 */
    raven_video_draw(rgba, 240, 160, 0, 1080, 1400);
    CHECK(viewport[2] == 1067 && viewport[3] == 800 && viewport[0] == 6 && viewport[1] == 600);
    raven_video_draw(rgba, 240, 160, 0, 120, 100);  /* below native size: fitted */
    CHECK(viewport[0] == 0 && viewport[2] == 120 && viewport[3] == 90);
    raven_video_set_options(0, 0, 100);
    raven_video_draw(rgba, 240, 160, 0, INT_MAX, 1);
    CHECK(viewport[2] == 1 && viewport[3] == 1 && viewport[1] == 0);
    raven_video_draw(rgba, 240, 160, 0, 1, INT_MAX);
    CHECK(viewport[2] == 1 && viewport[3] == 1 && viewport[1] == INT_MAX - 1);
    /* The picture's own shape, or none asked: as before, to the pixel. */
    const double own[] = {1.5, 1.5000001, 0.0, -1.0};
    for (unsigned i = 0; i < sizeof(own) / sizeof(own[0]); ++i) {
        raven_video_set_aspect_ratio(own[i]);
        raven_video_draw(rgba, 240, 160, 0, 599, 600);
        CHECK(viewport[0] == 0 && viewport[1] == 201 && viewport[2] == 599 && viewport[3] == 399);
    }
    raven_video_set_aspect_ratio(0.0);
    return 0;
}

static int persistent_options_use_uniforms_and_integer_viewports(void) {
    fresh();
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(brightness_value == 0.f && contrast_value == 100.f);
    CHECK(image_calls == 1 && sub_calls == 0 && uniform_calls == 3);
    raven_video_set_options(1, 20, 75);
    CHECK(uniform_calls == 3); // Setter is safe before a GL context is current.
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(viewport[0] == 60 && viewport[1] == 280 && viewport[2] == 480 && viewport[3] == 320);
    CHECK(brightness_value == 20.f && contrast_value == 75.f);
    CHECK(image_calls == 1 && sub_calls == 0 && draw_calls == 2);
    // Below native size, integer scale falls back to fitting rather than crop.
    raven_video_draw(rgba, 240, 160, 0, 120, 100);
    CHECK(viewport[0] == 0 && viewport[1] == 20 && viewport[2] == 120 && viewport[3] == 80);
    raven_video_reset();
    raven_video_init_gl();
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(viewport[2] == 480 && viewport[3] == 320);
    CHECK(brightness_value == 20.f && contrast_value == 75.f);
    raven_video_set_options(1, INT_MIN, INT_MAX);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(brightness_value == -50.f && contrast_value == 150.f);
    raven_video_set_options(0, INT_MAX, INT_MIN);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(brightness_value == 50.f && contrast_value == 50.f);
    CHECK(viewport[2] == 600 && viewport[3] == 400);
    CHECK(image_calls == 2 && sub_calls == 0);
    return 0;
}

static int effects_choose_the_filter_and_reach_the_shader(void) {
    fresh();
    raven_video_set_effect(RAVEN_VIDEO_EFFECT_NONE);
    raven_video_draw(rgba, 240, 160, 1, 600, 600);
    CHECK(mag_filter == GL_NEAREST && min_filter == GL_NEAREST && effect_value == 0.f);
    CHECK(source_size[0] == 240.f && source_size[1] == 160.f);
    CHECK(output_size[0] == 600.f && output_size[1] == 400.f);
    // Sharp pixels: the hardware's bilinear filter, without a new upload.
    raven_video_set_effect(RAVEN_VIDEO_EFFECT_SHARP);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(mag_filter == GL_LINEAR && min_filter == GL_LINEAR && effect_value == 1.f);
    CHECK(image_calls == 1 && sub_calls == 0);
    raven_video_set_effect(RAVEN_VIDEO_EFFECT_LCD);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(mag_filter == GL_NEAREST && effect_value == 2.f);
    raven_video_set_effect(99);
    raven_video_draw(rgba, 240, 160, 0, 600, 600);
    CHECK(effect_value == 0.f);
    // The choice survives a new context: the new texture starts filtered right.
    raven_video_set_effect(RAVEN_VIDEO_EFFECT_SHARP);
    raven_video_reset();
    raven_video_init_gl();
    mag_filter = min_filter = 0;
    raven_video_draw(rgba, 160, 144, 1, 320, 480);
    CHECK(mag_filter == GL_LINEAR && min_filter == GL_LINEAR && effect_value == 1.f);
    raven_video_set_effect(RAVEN_VIDEO_EFFECT_NONE);
    return 0;
}

int main(void) {
    if (allocation_updates_and_duplicate() || resize_and_context_lifecycle() ||
            invalid_frames_and_limits_clear_without_old_image() ||
            shader_failures_and_upload_failures_retry() || viewport_extremes_do_not_overflow() ||
            persistent_options_use_uniforms_and_integer_viewports() ||
            effects_choose_the_filter_and_reach_the_shader() ||
            television_pictures_are_stretched()) return 1;
    puts("RetroArch GLES subset: upload reuse, context/reset, bounds, errors, aspect and settings passed");
    return 0;
}
