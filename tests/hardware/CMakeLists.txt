# Hardware adapters: host-only tests, independent of the frontend implementation.
set(DRIVERS "${CMAKE_CURRENT_LIST_DIR}/../../android/src/main/cpp/hardware")
set(MEDIA "${CMAKE_CURRENT_LIST_DIR}/../../android/src/main/cpp/media")
set(CORE_HEADERS "${ravencore_SOURCE_DIR}/libretro/include")

add_executable(raven_native_input_test test_input_driver.c "${DRIVERS}/input/input_driver.c")
target_compile_features(raven_native_input_test PRIVATE c_std_11)
target_include_directories(raven_native_input_test PRIVATE "${DRIVERS}/input" "${CORE_HEADERS}")
add_test(NAME raven_native_input COMMAND raven_native_input_test)

add_executable(raven_native_sensor_test test_sensor_driver.c "${DRIVERS}/input/sensor_driver.c")
target_compile_features(raven_native_sensor_test PRIVATE c_std_11)
target_include_directories(raven_native_sensor_test PRIVATE
    "${DRIVERS}/input" "${CORE_HEADERS}" "${CMAKE_CURRENT_LIST_DIR}/fakes_sensors")
target_link_libraries(raven_native_sensor_test PRIVATE m)
add_test(NAME raven_native_sensors COMMAND raven_native_sensor_test)

add_executable(raven_native_preview_test test_state_thumbnail.c "${MEDIA}/state_thumbnail.c")
target_compile_features(raven_native_preview_test PRIVATE c_std_11)
target_include_directories(raven_native_preview_test PRIVATE "${MEDIA}")
add_test(NAME raven_native_preview COMMAND raven_native_preview_test)

add_executable(raven_native_game_picture_test test_game_picture.c "${MEDIA}/game_picture.c")
target_compile_features(raven_native_game_picture_test PRIVATE c_std_11)
target_include_directories(raven_native_game_picture_test PRIVATE
    "${MEDIA}" "${CMAKE_CURRENT_LIST_DIR}/../../frontend/include" "${CORE_HEADERS}")
add_test(NAME raven_native_game_picture COMMAND raven_native_game_picture_test)

add_executable(raven_native_state_progress_test test_state_progress.c "${MEDIA}/state_progress.c")
target_compile_features(raven_native_state_progress_test PRIVATE c_std_11)
target_include_directories(raven_native_state_progress_test PRIVATE "${MEDIA}")
add_test(NAME raven_native_state_progress COMMAND raven_native_state_progress_test)

find_package(Threads REQUIRED)
add_executable(raven_native_audio_test test_audio_pipeline.c
    "${DRIVERS}/audio/audio_pipeline.c" "${DRIVERS}/audio/sinc_resampler.c"
    "${DRIVERS}/audio/time_stretch.c" "${DRIVERS}/audio/aaudio/aaudio_driver.c")
target_compile_features(raven_native_audio_test PRIVATE c_std_11)
target_include_directories(raven_native_audio_test PRIVATE
    "${DRIVERS}/audio" "${DRIVERS}/audio/aaudio"
    "${CMAKE_CURRENT_LIST_DIR}/fakes_audio")
target_link_libraries(raven_native_audio_test PRIVATE Threads::Threads m ${CMAKE_DL_LIBS})
add_test(NAME raven_native_audio COMMAND raven_native_audio_test)

# Picture and sound together: the real cores, the pacer, the audio pipeline
# and the AAudio driver, to a fake device on its own clock, in virtual time.
add_executable(raven_native_av_sync_test test_av_sync.c
    "${DRIVERS}/audio/audio_pipeline.c" "${DRIVERS}/audio/sinc_resampler.c"
    "${DRIVERS}/audio/time_stretch.c" "${DRIVERS}/audio/aaudio/aaudio_driver.c")
target_compile_features(raven_native_av_sync_test PRIVATE c_std_11)
target_include_directories(raven_native_av_sync_test PRIVATE
    "${DRIVERS}/audio" "${DRIVERS}/audio/aaudio"
    "${CMAKE_CURRENT_LIST_DIR}/fakes_audio")
target_link_libraries(raven_native_av_sync_test PRIVATE raven_frontend Threads::Threads m)
add_dependencies(raven_native_av_sync_test ravenemu_gbc_libretro ravenemu_gba_libretro)
add_test(NAME raven_native_av_sync COMMAND raven_native_av_sync_test
    $<TARGET_FILE:ravenemu_gbc_libretro>
    $<TARGET_FILE:ravenemu_gba_libretro>)

add_executable(raven_native_sinc_test test_sinc_resampler.c "${DRIVERS}/audio/sinc_resampler.c")
target_compile_features(raven_native_sinc_test PRIVATE c_std_11)
target_include_directories(raven_native_sinc_test PRIVATE "${DRIVERS}/audio")
target_link_libraries(raven_native_sinc_test PRIVATE m)
add_test(NAME raven_native_sinc COMMAND raven_native_sinc_test)

add_executable(raven_native_stretch_test test_time_stretch.c "${DRIVERS}/audio/time_stretch.c")
target_compile_features(raven_native_stretch_test PRIVATE c_std_11)
target_include_directories(raven_native_stretch_test PRIVATE "${DRIVERS}/audio")
target_link_libraries(raven_native_stretch_test PRIVATE m)
add_test(NAME raven_native_stretch COMMAND raven_native_stretch_test)

add_executable(raven_native_video_test test_gles2_renderer.c "${DRIVERS}/video/gles2/gles2_renderer.c"
    fake_shader_state.c)
target_compile_features(raven_native_video_test PRIVATE c_std_11)
target_include_directories(raven_native_video_test PRIVATE
    "${DRIVERS}/video/gles2" "${DRIVERS}/video/shaders" "${CMAKE_CURRENT_LIST_DIR}/fake_gles2")
add_test(NAME raven_native_video COMMAND raven_native_video_test)

# Imported shader presets: the .glslp reader and the .glsl stages, no GL.
add_executable(raven_native_shader_preset_test test_shader_preset.c
    "${DRIVERS}/video/shaders/shader_preset.c" "${DRIVERS}/video/shaders/shader_source.c")
target_compile_features(raven_native_shader_preset_test PRIVATE c_std_11)
target_include_directories(raven_native_shader_preset_test PRIVATE
    "${DRIVERS}/video/shaders" "${CMAKE_CURRENT_LIST_DIR}/fake_gles2")
add_test(NAME raven_native_shader_preset COMMAND raven_native_shader_preset_test)

option(RAVEN_VIDEO_PIXEL_TESTS "Run EGL software shader verification" OFF)
if(RAVEN_VIDEO_PIXEL_TESTS)
    find_package(Python3 REQUIRED COMPONENTS Interpreter)
    find_library(RAVEN_PIXEL_GL NAMES GLESv2 GL libGL.so.1 REQUIRED)
    find_library(RAVEN_PIXEL_EGL NAMES EGL libEGL.so.1 REQUIRED)
    add_library(raven_native_video_pixels SHARED "${DRIVERS}/video/gles2/gles2_renderer.c"
        "${DRIVERS}/video/shaders/shader_preset.c" "${DRIVERS}/video/shaders/shader_source.c"
        "${DRIVERS}/video/shaders/shader_chain.c" "${DRIVERS}/video/shaders/shader_state.c")
    target_compile_features(raven_native_video_pixels PRIVATE c_std_11)
    target_include_directories(raven_native_video_pixels PRIVATE "${CMAKE_CURRENT_LIST_DIR}/fake_gles2"
        "${DRIVERS}/video/shaders")
    target_link_libraries(raven_native_video_pixels PRIVATE "${RAVEN_PIXEL_GL}" Threads::Threads)
    add_test(NAME raven_native_video_pixels COMMAND "${Python3_EXECUTABLE}"
        "${CMAKE_CURRENT_LIST_DIR}/../../scripts/test_native_video_pixels.py"
        $<TARGET_FILE:raven_native_video_pixels> --egl "${RAVEN_PIXEL_EGL}" --gl "${RAVEN_PIXEL_GL}")
    # The same library, through presets written for the test.
    add_test(NAME raven_native_shader_pixels COMMAND "${Python3_EXECUTABLE}"
        "${CMAKE_CURRENT_LIST_DIR}/../../scripts/test_native_shader_pixels.py"
        $<TARGET_FILE:raven_native_video_pixels> --egl "${RAVEN_PIXEL_EGL}" --gl "${RAVEN_PIXEL_GL}")
endif()
if(CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
    target_compile_options(raven_native_audio_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_av_sync_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_video_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_shader_preset_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_sensor_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_game_picture_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_state_progress_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_sinc_test PRIVATE -Wall -Wextra -Wpedantic)
    target_compile_options(raven_native_stretch_test PRIVATE -Wall -Wextra -Wpedantic)
endif()
