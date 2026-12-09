ThisBuild / organization := "io.github.dcrobin1973"
ThisBuild / version      := "0.1.0"
ThisBuild / scalaVersion := "3.10.1"

lazy val root = (project in file("."))
  .settings(
    name := "fenster",
    libraryDependencies ++= Seq(
      "com.thesamet.scalapb" %% "scalapb-runtime" % "0.11.21",
      "com.lihaoyi"          %% "upickle"        % "4.4.3",
    ),
    Compile / PB.protoSources := Seq(baseDirectory.value / "proto"),
    Compile / PB.targets     := Seq(
      scalapb.gen(flatPackage = true) -> (Compile / sourceManaged).value / "scala"
    ),
  )
