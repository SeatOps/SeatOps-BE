package deachanPJ.deachan.sample.classroom.domain.model;

public record SampleClassroom(Long id, Long academyId, String name) {

    public static SampleClassroom create(Long academyId, String name) {
        return new SampleClassroom(null, academyId, name);
    }

    public SampleClassroom rename(String newName) {
        return new SampleClassroom(id, academyId, newName);
    }
}
