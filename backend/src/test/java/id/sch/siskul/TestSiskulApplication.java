package id.sch.siskul;

import org.springframework.boot.SpringApplication;

public class TestSiskulApplication {

  public static void main(String[] args) {
    SpringApplication.from(SiskulApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
