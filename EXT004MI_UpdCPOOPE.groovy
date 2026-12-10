/****************************************************************************************
 Extension Name: EXT004MI/UpdCPOOPE
 Type: ExtendM3Transaction
 Script Author: Amit Powar
 Date: 2026-11-24
 Description:
 Updates the accounting number (NAANBR) in table CPOOPE
 for a given transaction date filter.

 Revision History:
 Name                    Date             Version          Description of Changes
 Amit Powar              2026-11-24       1.0              Initial development - IRD-INA-00010-CAS3xx Blocco Contabilizzazione CA
*****************************************************************************************/
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

public class UpdCPOOPE extends ExtendM3Transaction {
  private final MIAPI mi
  private final DatabaseAPI database
  private final ProgramAPI program
  private final MessageAPI message

  private int iCONO
  private String iDIVI
  private int iZTDA

  private static final int BLOCK_ANBR = 99999999
  private static final int MAX_RECORDS = 9900
  private int updatedCount = 0
  private String userLanguage

  public UpdCPOOPE(MIAPI mi, DatabaseAPI database, ProgramAPI program, MessageAPI message) {
    this.mi = mi
    this.database = database
    this.program = program
    this.message = message
  }

  public void main() {
    userLanguage = program.getLDAZD().get("LANC") as String

    int currentCompany = program.getLDAZD().CONO

    iCONO = mi.in.get("CONO") == null ? currentCompany : (Integer) mi.in.get("CONO")
    iDIVI = mi.in.get("DIVI") == null ? "" : mi.in.get("DIVI").toString().trim()
    iZTDA = mi.in.get("ZTDA") == null ? 0 : (Integer) mi.in.get("ZTDA")
    
    if(!isValidCompany(iCONO)){
      mi.error(message.getMessage("MVX", userLanguage, "WCO0103", [iCONO.toString()]))
      return 
    }
    if(!isValidDivision(iCONO,iDIVI)){
      mi.error(message.getMessage("MVX", userLanguage, "WDI0103", [iDIVI]))
      return 
    }
    if(!calendarDateExists(iCONO,iDIVI,iZTDA)){
      mi.error(message.getMessage("MVX", userLanguage, "WTD0103", [iZTDA.toString()]))
      return 
    }

    ExpressionFactory expression = database.getExpressionFactory("CPOOPE")
    expression = expression.eq("NAANBR", "0")
    expression = expression.and(expression.le("NAOCDT", iZTDA.toString()))
    DBAction query = database.table("CPOOPE").index("00").matching(expression)
        .selection("NACONO", "NADIVI", "NAOCDT", "NAANBR", "NALMDT", "NACHNO", "NACHID")
        .build()
    DBContainer container = query.getContainer()
    container.set("NACONO", iCONO)
    container.set("NADIVI", iDIVI)
     // Sets the blocking accounting number and the audit fields on the locked record, then updates it
    Closure<Integer> updateCallBack = { LockedResult lockedResult ->
      lockedResult.set("NAANBR", BLOCK_ANBR)
      lockedResult.set("NALMDT", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")).toInteger())
      lockedResult.set("NACHNO", lockedResult.getInt("NACHNO") + 1)
      lockedResult.set("NACHID", program.getUser())

      lockedResult.update()
      updatedCount++
    }

    // Called for each record found by readAll; locks the record and passes it to updateCallBack
    Closure<?> readCallBack = { DBContainer data ->
      query.readLock(data, updateCallBack)
    }

    query.readAll(container, 2, MAX_RECORDS, readCallBack)

    if (updatedCount == 0) {
      // Record does not exist
      mi.error(message.getMessage("MVX", userLanguage, "XRE0103", []))
      return
    }
    // Return the final count of updated records
    mi.outData.put("ZCNT", String.valueOf(updatedCount))
    mi.write()
  }
   /**
   * Validates that the specified company exists in M3.
   * @return true if the company exists; 
   * otherwise false
   */
  private boolean isValidCompany(int inCONO) {
    DBAction dbActionCMNCMP = database.table("CMNCMP").index("00").selection("JICONO").build()
    DBContainer dbContainerCMNCMP = dbActionCMNCMP.getContainer()
    dbContainerCMNCMP.set("JICONO", inCONO)
    return dbActionCMNCMP.read(dbContainerCMNCMP)
  }
  
  /**
   * Validates that the specified company and division exist in M3 (table CMNDIV).
   * @return true if the division exists for the company; otherwise false
   */
  private boolean isValidDivision(int inCONO, String inDIVI) {
    DBAction dbActionCMNDIV = database.table("CMNDIV").index("00").selection("CCCONO","CCDIVI").build()
    DBContainer dbContainerCMNDIV = dbActionCMNDIV.getContainer()
    dbContainerCMNDIV.set("CCCONO", inCONO)
    dbContainerCMNDIV.set("CCDIVI", inDIVI)
    return dbActionCMNDIV.read(dbContainerCMNDIV)
  }
  
  /**
   * Checks that the given date (yyyyMMdd) exists in the system calendar (CRS900, table CSYCAL)
   * for the given company and division.
   * @return true if the date exists; otherwise false
   */
  private boolean calendarDateExists(int inCONO,String inDIVI,int inDate) {
    DBAction dbAction = database.table("CSYCAL").index("00").selection("CDCONO","CDDIVI","CDYMD8").build()
    DBContainer containerCSYCAL = dbAction.getContainer()
    containerCSYCAL.set("CDCONO", inCONO)
    containerCSYCAL.set("CDDIVI", inDIVI)
    containerCSYCAL.set("CDYMD8", inDate)
    return dbAction.read(containerCSYCAL)
  }
}