extends SceneTree

var cam: Camera3D
var cam_yaw := 0.0
var track_p: CharacterBody3D

const AreaBuild = preload("res://area_build.gd")

func _init():
	call_deferred("go")

func go():
	var world := Node3D.new()
	root.add_child(world)
	var info: Dictionary = AreaBuild.build(world)
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_COLOR
	e.background_color = Color(0.62, 0.68, 0.75)
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.75, 0.76, 0.8)
	e.ambient_light_energy = 0.9
	env.environment = e
	world.add_child(env)
	var l := DirectionalLight3D.new()
	l.rotation_degrees = Vector3(-45, -25, 0)
	world.add_child(l)
	cam = Camera3D.new()
	world.add_child(cam)
	cam.current = true
	for cid in ["M", "W"]:
		await run_route(cid, world, info)
	print("AREA_DONE")
	quit()

func steps(k: int):
	for j in range(k):
		await physics_frame

func follow(p: CharacterBody3D):
	var ry: float = cam_yaw
	if p.move_dir.length() > 0.01:
		ry = atan2(p.move_dir.x, p.move_dir.z)
		cam_yaw = ry
	var back := Vector3(sin(ry), 0, cos(ry))
	cam.position = cam.position.lerp(p.global_position - back * 3.6 + Vector3(0, 2.0, 0), 0.35)
	cam.look_at(p.global_position + Vector3(0, 1.05, 0), Vector3.UP)

func front_cam(p: CharacterBody3D):
	var fy: float = p.holder.rotation.y
	var fwd := Vector3(sin(fy), 0, cos(fy))
	var right := Vector3(cos(fy), 0, -sin(fy))
	cam.position = p.global_position + fwd * 3.9 + right * 1.2 + Vector3(0, 1.5, 0)
	cam.look_at(p.global_position + Vector3(0, 0.95, 0), Vector3.UP)

func cap(cid: String, n: int, p: CharacterBody3D):
	follow(p)
	await process_frame
	await process_frame
	root.get_texture().get_image().save_png("/tmp/area_%s_%02d.png" % [cid, n])
	print("AREA_FRAME ", cid, " ", n, " pos=", p.global_position)

# capture 8 samples across the gesture clip from a front 3/4 camera.
# sample k is taken k*10 physics steps after the do_gesture call.
func gesture_burst(cid: String, gname: String, substr: String, p: CharacterBody3D):
	p.do_gesture(substr)
	for k in range(1, 9):
		await steps(10)
		front_cam(p)
		await process_frame
		await process_frame
		root.get_texture().get_image().save_png("/tmp/gest_%s_%s_%d.png" % [cid, gname, k * 10])
		print("GEST_FRAME ", cid, " ", gname, " step=", k * 10)
	# let the gesture finish
	while p.gesture_left > 0.0:
		await steps(10)

func run_route(cid: String, world: Node3D, info: Dictionary):
	var p := CharacterBody3D.new()
	p.set_script(load("res://player.gd"))
	world.add_child(p)
	p.setup(cid)
	track_p = p
	p.global_position = info["spawn"]
	cam.position = info["spawn"] + Vector3(0, 2.0, 3.6)
	await steps(40)
	var n := 0
	await cap(cid, n, p); n += 1
	# walk, then run toward the steps (-Z), auto-jump when blocked by a riser
	p.move_dir = Vector3(0, 0, -1)
	for i in range(4):
		await steps(24)
		await cap(cid, n, p); n += 1
	p.run = true
	for i in range(4):
		await steps(30)
		if p.is_on_wall() and p.is_on_floor():
			p.want_jump = true
		await cap(cid, n, p); n += 1
	p.run = false
	for i in range(5):
		await steps(24)
		if p.is_on_wall() and p.is_on_floor():
			p.want_jump = true
		await cap(cid, n, p); n += 1
	p.move_dir = Vector3.ZERO
	await steps(12)
	# vic on the platform, sampled across the clip from the front
	await gesture_burst(cid, "vic", "vic", p)
	# walk back toward the camera, then wave
	p.move_dir = Vector3(0, 0, 1)
	await steps(30)
	p.move_dir = Vector3.ZERO
	await steps(10)
	await gesture_burst(cid, "wave", "wave", p)
	p.queue_free()
	track_p = null
	await process_frame
