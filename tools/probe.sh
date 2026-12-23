#!/usr/bin/env bash
# Sonda sygnatur (tylko nazwy/sygnatury) - uzywana na galezi "probe".
cd "$1"
J=$(find .gradle ~/.gradle -name 'minecraft-merged*.jar' 2>/dev/null | grep -v sources | grep -i 'mappings' | head -1)
echo "JAR=$J"
L=$(mktemp); jar tf "$J" > "$L"
echo "=== klasy"
grep -E 'SkyRenderer|SkyRenderState|FogRenderer|FogParameters|FogData|/RenderType\.class|/RenderTypes\.class|RenderPipelines\.class|/Display(\$[A-Za-z]+)?\.class|CloudRenderer\.class|ItemInHandRenderer\.class|util/Brightness|EnvironmentAttributes\.class' "$L"
cls() { grep -E "/$1\.class\$" "$L" | head -1 | sed 's/\.class$//; s#/#.#g'; }
p() { n=$(cls "$1"); echo "=== $n"; javap -p -cp "$J" "$n"; }
f() { n=$(cls "$1"); echo "=== $n ~ $2"; javap -p -cp "$J" "$n" | grep -E "$2"; }
p SkyRenderer
f LevelRenderer 'Sky|sky|Cloud|cloud|Weather'
p FogRenderer
f 'Display' 'set|DATA_'
f 'Display\$TextDisplay' 'set|DATA_|FLAG'
f 'Display\$ItemDisplay' 'set|DATA_'
f SynchedEntityData ' set\('
f RenderType '(beaconBeam|celestial|entityTranslucentEmissive|guiTextured|eyes|lightning)\('
f RenderTypes '(beaconBeam|celestial|entityTranslucentEmissive|eyes|lightning)\('
f RenderSystem 'ShaderFog|ModelView'
f GameRenderer 'getFov|getMainCamera|fogRenderer'
f ItemInHandRenderer 'renderArmWithItem'
f ClientLevel 'DayTime|setTimeFromServer|addEntity|removeEntity|getSkyColor'
f 'ClientLevel\$ClientLevelData' 'set'
f ClientPacketListener 'handleSetTime'
p Camera
p Brightness
f Transformation 'public com.mojang.math.Transformation\('
f MultiBufferSource\\\$BufferSource 'getBuffer|endBatch'
p VertexConsumer
echo "=== sky pass wywolania"
javap -c -p -cp "$J" net.minecraft.client.renderer.LevelRenderer | awk '/^  [a-z].*\(.*\);$/ {show = /addSkyPass|lambda\$addSkyPass/} show && /invoke/ {sub(/^.*\/\/ /,""); print}'
echo "=== fog apply"
javap -c -p -cp "$J" $(cls FogRenderer) | awk '/^  [a-z].*\(.*\);$/ {show = /setupFog|computeFogColor/; if (show) print} show && /invoke/ {sub(/^.*\/\/ /,""); print}' | head -80
for G in $(find .gradle ~/.gradle -name '*client-gametest-api*.jar' 2>/dev/null | grep -v sources | grep -i remap | head -1); do
  echo "=== $G"
  for c in $(jar tf "$G" | grep -E 'client/gametest/v1/.*\.class$' | sed 's/\.class$//; s#/#.#g'); do javap -cp "$G:$J" "$c"; done
done
