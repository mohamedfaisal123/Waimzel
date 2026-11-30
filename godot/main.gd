extends Node3D
# Embedded-Godot test scene: dragon controlled by the Java host (left/right/up/down).
const ANIM_FLY := "CharacterArmature|Fast_Flying"
var dragon: Node3D; var cam: Camera3D; var vel := Vector2.ZERO; var dirv := Vector2.ZERO
var bridge = null
var ground: MeshInstance3D
func _ready() -> void:
	var env := Environment.new(); env.background_mode = Environment.BG_COLOR; env.background_color = Color(0.45, 0.62, 0.9)
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; env.ambient_light_color = Color(0.7, 0.75, 0.9); env.ambient_light_energy = 0.7
	var we := WorldEnvironment.new(); we.environment = env; add_child(we)
	var sun := DirectionalLight3D.new(); sun.rotation_degrees = Vector3(-50, -30, 0); add_child(sun)
	var gm := MeshInstance3D.new(); var pm := PlaneMesh.new(); pm.size = Vector2(1200, 1200); gm.mesh = pm
	var gmat := StandardMaterial3D.new(); gmat.albedo_color = Color(0.3, 0.55, 0.25); gm.material_override = gmat; add_child(gm); ground = gm
	for i in 160:
		var b := MeshInstance3D.new(); var bm := BoxMesh.new(); bm.size = Vector3(2, 3 + randf() * 6, 2); b.mesh = bm; b.position = Vector3(randf_range(-200, 200), bm.size.y / 2, randf_range(-200, 200))
		var m := StandardMaterial3D.new(); m.albedo_color = Color(0.5, 0.45, 0.4); b.material_override = m; add_child(b); props.append(b)
	var inst: Node3D = (load("res://assets/dragon_evolved.glb") as PackedScene).instantiate()
	dragon = Node3D.new(); add_child(dragon); dragon.add_child(inst); inst.rotation.y = PI
	var box := AABB(); var first := true
	for mm in inst.find_children("*", "MeshInstance3D", true, false):
		var a: AABB = (mm as MeshInstance3D).global_transform * (mm as MeshInstance3D).get_aabb()
		box = a if first else box.merge(a); first = false
	inst.scale = Vector3.ONE * (5.0 / maxf(box.size.x, maxf(box.size.y, box.size.z)))
	var aps := inst.find_children("*", "AnimationPlayer", true, false)
	if aps.size() > 0:
		var p := aps[0] as AnimationPlayer
		var an := p.get_animation(ANIM_FLY)
		if an: an.loop_mode = Animation.LOOP_LINEAR; p.play(ANIM_FLY)
	dragon.position = Vector3(0, 12, 0)
	cam = Camera3D.new(); add_child(cam); cam.fov = 65
	if not Engine.has_singleton("HostBridge"): print("HostBridge NOT found")
	if Engine.has_singleton("HostBridge"):
		bridge = Engine.get_singleton("HostBridge")
		bridge.connect("move_dir", _on_move)
		print("HostBridge connected")
		bridge.sceneReady()
var last_ack := 0
func _on_move(x: float, y: float) -> void:
	if bridge != null and Time.get_ticks_msec() - last_ack > 400:
		last_ack = Time.get_ticks_msec(); bridge.signalAck(x, y)
	dirv = Vector2(clampf(x, -1, 1), clampf(y, -1, 1))
const SPEED := 16.0   # constant forward speed, the joystick only steers
var yaw := 0.0; var pitch := 0.0; var roll := 0.0
var props: Array = []
func _process(dt: float) -> void:
	if OS.get_name() != "Android":
		dirv = Vector2(Input.get_axis("ui_left", "ui_right"), Input.get_axis("ui_down", "ui_up"))
		if "--auto" in OS.get_cmdline_user_args():
			var t := Time.get_ticks_msec() / 1000.0
			dirv = Vector2(sin(t * 0.9), cos(t * 0.6) * 0.8)
	yaw -= dirv.x * 1.2 * dt
	pitch = lerpf(pitch, dirv.y * 0.35, clampf(dt * 4.0, 0, 1))
	roll = lerpf(roll, -dirv.x * 0.6, clampf(dt * 4.0, 0, 1))
	dragon.basis = Basis(Vector3.UP, yaw) * Basis(Vector3.RIGHT, pitch) * Basis(Vector3.FORWARD, roll)
	var fwd := Vector3(-sin(yaw), 0, -cos(yaw))
	dragon.position += fwd * SPEED * dt
	dragon.position.y = clampf(dragon.position.y + dirv.y * 10.0 * dt, 3.0, 45.0)
	cam.position = dragon.position - fwd * 15.0 + Vector3(0, 4.5, 0)
	cam.look_at(dragon.position + fwd * 8.0, Vector3.UP)
	ground.position = Vector3(dragon.position.x, 0, dragon.position.z)
	for b in props:
		var d: Vector3 = b.position - dragon.position
		if absf(d.x) > 200: b.position.x -= signf(d.x) * 400
		if absf(d.z) > 200: b.position.z -= signf(d.z) * 400
